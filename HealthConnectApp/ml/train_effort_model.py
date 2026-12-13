#!/usr/bin/env python3
"""
CycleHealth on-device MLP trainer (pure Python 3 stdlib, zero external dependencies).

Streams the real 806k+ row `archive/cycling_master_dataset.csv`, applies deterministic
stratified reservoir sampling across terrain types (`flat`, `hilly`, `mountainous`, `mixed`),
derives physics-grounded cycling power, calories, heart rate, and physiological targets
from real race & weather columns, pairs them with realistic recreational-scale rides
anchored in the same real terrain/weather distributions, splits 80/20 train/validation,
and trains a 3-layer MLP (6 -> 12 ReLU -> 6 ReLU -> 4 Sigmoid).

Exports weights, normalization constants, dataset provenance, and validation diagnostics to:
    HealthConnectApp/app/src/main/assets/cycling_effort_model.json
"""

import argparse
import csv
import json
import math
import os
import random
import time


SEED = 42
STRATUM_CAP = 750  # 4 strata x 750 = 3,000 real sampled rows
TERRAINS = ("flat", "hilly", "mountainous", "mixed")
EPOCHS = 240
BATCH_SIZE = 32
LEARNING_RATE = 0.10
MOMENTUM = 0.85

# Fixed physiological normalization constants (mirrored in CyclingEffortMlEngine.kt)
HR_REST_FLOOR = 55.0
MAX_DISTANCE_KM = 100.0
MAX_DURATION_MIN = 240.0
MAX_SPEED_KMH = 45.0
MAX_CALORIES_KCAL = 2500.0

GRAVITY = 9.80665
JOULES_PER_KCAL = 4184.0
METABOLIC_EFFICIENCY = 0.24
DRIVETRAIN_EFFICIENCY = 0.97


def clamp(value: float, low: float = 0.0, high: float = 1.0) -> float:
    return max(low, min(high, value))


def sigmoid(z: float) -> float:
    if z >= 0.0:
        ez = math.exp(-z)
        return 1.0 / (1.0 + ez)
    ez = math.exp(z)
    return ez / (1.0 + ez)


def relu(z: float) -> float:
    return z if z > 0.0 else 0.0


def parse_float(raw: str | None) -> float | None:
    if not raw:
        return None
    try:
        val = float(raw)
        return val if math.isfinite(val) else None
    except ValueError:
        return None


def parse_int(raw: str | None) -> int | None:
    if not raw:
        return None
    try:
        return int(float(raw))
    except ValueError:
        return None


def parse_rider_age(race_year_raw: str | None, dob_raw: str | None) -> int:
    race_year = parse_int(race_year_raw)
    if dob_raw and race_year and len(dob_raw) >= 4:
        birth_year = parse_int(dob_raw[:4])
        if birth_year and 1940 <= birth_year <= race_year - 16:
            return int(clamp(race_year - birth_year, 18, 65))
    return 27


def normalize_features(
    avg_hr: float,
    max_hr: float,
    distance_km: float,
    duration_min: float,
    avg_speed_kmh: float,
    calories_kcal: float,
    rider_age: int,
) -> list[float]:
    hr_max_tanaka = max(120.0, 208.0 - 0.7 * rider_age)
    hr_span = max(1.0, hr_max_tanaka - HR_REST_FLOOR)

    avg_hr_ratio = clamp((avg_hr - HR_REST_FLOOR) / hr_span) if avg_hr > 0.0 else 0.0
    max_hr_ratio = clamp((max_hr - HR_REST_FLOOR) / hr_span) if max_hr > 0.0 else 0.0
    distance_norm = clamp(distance_km / MAX_DISTANCE_KM)
    duration_norm = clamp(duration_min / MAX_DURATION_MIN)
    speed_norm = clamp(avg_speed_kmh / MAX_SPEED_KMH)
    calories_norm = clamp(calories_kcal / MAX_CALORIES_KCAL)

    return [
        avg_hr_ratio,
        max_hr_ratio,
        distance_norm,
        duration_norm,
        speed_norm,
        calories_norm,
    ]


def compute_mechanical_power_w(
    speed_kmh: float,
    avg_gradient_pct: float,
    wind_speed_kmh: float,
    temperature_c: float,
    total_mass_kg: float,
    cda: float,
    crr: float = 0.0045,
) -> float:
    """
    Physics-grounded cycling power model (Martin et al. 1998):
      P_total = (P_aero + P_rolling + P_gravity) / drivetrain_efficiency
    """
    v = max(0.0, speed_kmh / 3.6)
    if v <= 0.0:
        return 0.0

    # Air density adjusted for temperature (ideal gas approximation at sea level)
    temp_k = clamp(273.15 + temperature_c, 250.0, 325.0)
    rho = 1.225 * (288.15 / temp_k)

    # Effective wind resistance (partial headwind/crosswind exposure)
    v_wind = 0.22 * max(0.0, wind_speed_kmh / 3.6)
    v_air = v + v_wind

    grade = clamp(avg_gradient_pct / 100.0, 0.0, 0.25)
    sin_theta = grade / math.sqrt(1.0 + grade * grade)
    cos_theta = 1.0 / math.sqrt(1.0 + grade * grade)

    p_aero = 0.5 * rho * cda * (v_air * v_air) * v
    p_roll = crr * total_mass_kg * GRAVITY * cos_theta * v
    p_grav = total_mass_kg * GRAVITY * sin_theta * v

    return max(20.0, (p_aero + p_roll + p_grav) / DRIVETRAIN_EFFICIENCY)


def compute_physiological_targets(
    x: list[float],
    env_stress: float,
    rng: random.Random,
) -> list[float]:
    """
    Consistent physiological target mapping in [0, 1] anchored to the 6 normalized
    Health Connect features + bounded real-world terrain/weather/attrition stress:
      y0: effortNorm    -> effortScore (0..100)
      y1: fatigueNorm   -> fatigueRiskPercent (0..100) & recoveryHours (4..48h)
      y2: cadenceNorm   -> recommendedCadenceRpm (65..100 RPM)
      y3: readinessNorm -> readinessScore (15..100)
    """
    avg_hr, max_hr, dist, dur, speed, cals = x

    hr_intensity = avg_hr ** 1.45
    peak_intensity = max_hr ** 1.35

    effort = (
        0.50 * hr_intensity
        + 0.16 * peak_intensity
        + 0.14 * (speed ** 1.2)
        + 0.14 * dur
        + 0.12 * cals
        + 0.14 * (hr_intensity * dur)
        + 0.03 * env_stress
    )
    effort = clamp(effort + rng.gauss(0.0, 0.012), 0.02, 0.98)

    fatigue = (
        0.34 * dur
        + 0.28 * hr_intensity
        + 0.16 * dist
        + 0.14 * cals
        + 0.08 * peak_intensity
        + 0.18 * (hr_intensity * dur)
        + 0.03 * env_stress
    )
    fatigue = clamp(fatigue + rng.gauss(0.0, 0.012), 0.02, 0.98)

    cadence = (
        0.20
        + 0.36 * (speed ** 1.1)
        + 0.30 * hr_intensity
        + 0.10 * peak_intensity
        - 0.06 * dur * (1.0 - avg_hr)
    )
    cadence = clamp(cadence + rng.gauss(0.0, 0.015), 0.08, 0.95)

    aerobic_bonus = 0.06 * math.exp(-((avg_hr - 0.50) ** 2) / 0.05) * (1.0 - dur)
    readiness = 0.95 - 0.80 * fatigue - 0.08 * max_hr + aerobic_bonus - 0.02 * env_stress
    readiness = clamp(readiness + rng.gauss(0.0, 0.012), 0.04, 0.98)

    return [effort, fatigue, cadence, readiness]


def stream_stratified_rows(
    csv_path: str,
    stratum_cap: int,
    rng: random.Random,
) -> tuple[list[dict], int, int, dict[str, int]]:
    """
    Single-pass streaming reservoir sampling over `cycling_master_dataset.csv`
    stratified by `terrain_type` (`flat`, `hilly`, `mountainous`, `mixed`).
    """
    reservoirs: dict[str, list[dict]] = {t: [] for t in TERRAINS}
    stratum_seen: dict[str, int] = {t: 0 for t in TERRAINS}
    rows_scanned = 0
    valid_rows_filtered = 0

    with open(csv_path, "r", encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f)
        for row in reader:
            rows_scanned += 1

            if row.get("data_quality_flag") != "OK" or row.get("race_status") != "finished":
                continue

            terrain = (row.get("terrain_type") or "").strip().lower()
            if terrain not in reservoirs:
                continue

            dist_km = parse_float(row.get("race_distance_km"))
            dur_s = parse_float(row.get("race_duration_seconds"))
            speed_kmh = parse_float(row.get("average_speed_kmh"))
            elev_m = parse_float(row.get("elevation_gain_m"))
            avg_grad = parse_float(row.get("average_gradient_percent"))
            temp_c = parse_float(row.get("temperature_c"))
            wind_kmh = parse_float(row.get("wind_speed_kmh"))

            if (
                dist_km is None
                or dur_s is None
                or speed_kmh is None
                or elev_m is None
                or avg_grad is None
                or temp_c is None
                or wind_kmh is None
            ):
                continue

            if not (5.0 <= dist_km <= 300.0):
                continue
            if not (600.0 <= dur_s <= 36000.0):
                continue
            if not (12.0 <= speed_kmh <= 58.0):
                continue
            if elev_m < 0.0 or avg_grad < 0.0 or wind_kmh < 0.0:
                continue

            valid_rows_filtered += 1
            stratum_seen[terrain] += 1
            seen = stratum_seen[terrain]
            bucket = reservoirs[terrain]

            # Reservoir sampling: only build the compact record if selected
            if len(bucket) < stratum_cap:
                replace_idx = len(bucket)
            else:
                j = rng.randrange(seen)
                if j >= stratum_cap:
                    continue
                replace_idx = j

            max_grad = parse_float(row.get("maximum_gradient_percent"))
            num_climbs = parse_float(row.get("number_of_climbs"))
            finish_pos = parse_float(row.get("finishing_position"))
            num_part = parse_float(row.get("number_of_participants"))
            num_fin = parse_float(row.get("number_of_finishers"))
            age = parse_rider_age(row.get("race_year"), row.get("date_of_birth"))

            record = {
                "terrain": terrain,
                "dist_km": dist_km,
                "dur_s": dur_s,
                "speed_kmh": speed_kmh,
                "elev_m": elev_m,
                "avg_grad": avg_grad,
                "max_grad": max_grad if (max_grad is not None and max_grad >= 0.0) else avg_grad * 2.5,
                "num_climbs": num_climbs if (num_climbs is not None and num_climbs >= 0.0) else 0.0,
                "temp_c": temp_c,
                "wind_kmh": wind_kmh,
                "finish_pos": finish_pos if (finish_pos is not None and finish_pos > 0.0) else 50.0,
                "num_part": num_part if (num_part is not None and num_part > 0.0) else 100.0,
                "num_fin": num_fin if (num_fin is not None and num_fin >= 0.0) else 85.0,
                "age": age,
            }

            if replace_idx == len(bucket):
                bucket.append(record)
            else:
                bucket[replace_idx] = record

    sampled: list[dict] = []
    for t in TERRAINS:
        sampled.extend(reservoirs[t])

    return sampled, rows_scanned, valid_rows_filtered, stratum_seen


def build_training_samples(
    sampled_rows: list[dict],
    rng: random.Random,
) -> list[tuple[list[float], list[float]]]:
    """
    Converts real sampled CSV rows into physics-grounded (X, Y) training pairs:
      1. Direct real race rows (pro telemetry derived from real speed, gradient, weather, attrition).
      2. Recreational/amateur-scaled counterparts grounded in the exact same real terrain,
         gradient, elevation density, and weather distributions so the MLP generalizes cleanly
         to everyday 10-75 km Health Connect rides.
      3. Boundary anchors (zero-activity & ultra-light recovery spins).
    """
    dataset: list[tuple[list[float], list[float]]] = []

    for idx, rec in enumerate(sampled_rows):
        age = rec["age"]
        hr_max = max(120.0, 208.0 - 0.7 * age)

        # --- 1. Direct real pro race sample ---
        # Peloton drafting reduces effective CdA (~0.22-0.26 depending on terrain)
        terrain_cda = {
            "flat": 0.21,
            "mixed": 0.23,
            "hilly": 0.25,
            "mountainous": 0.27,
        }.get(rec["terrain"], 0.23)

        power_w = compute_mechanical_power_w(
            speed_kmh=rec["speed_kmh"],
            avg_gradient_pct=rec["avg_grad"],
            wind_speed_kmh=rec["wind_kmh"],
            temperature_c=rec["temp_c"],
            total_mass_kg=74.0,
            cda=terrain_cda,
        )
        calories_kcal = (power_w * rec["dur_s"]) / METABOLIC_EFFICIENCY / JOULES_PER_KCAL
        dur_min = rec["dur_s"] / 60.0

        # Real intensity factor combining power/FTP, climbing, weather, position, and attrition
        pro_ftp_w = 370.0
        power_ratio = clamp(power_w / pro_ftp_w, 0.35, 1.30)
        climb_stress = clamp(
            (rec["elev_m"] / 3500.0) * 0.50
            + (rec["max_grad"] / 18.0) * 0.25
            + (rec["num_climbs"] / 8.0) * 0.25,
            0.0,
            1.0,
        )
        thermal_stress = clamp(abs(rec["temp_c"] - 18.0) / 22.0, 0.0, 1.0)
        wind_stress = clamp(rec["wind_kmh"] / 35.0, 0.0, 1.0)
        pos_ratio = clamp(rec["finish_pos"] / max(1.0, rec["num_part"]), 0.01, 1.0)
        # Front finishers sustain higher race intensity; attrition reflects harsh conditions
        front_effort = 1.0 - 0.65 * pos_ratio
        attrition = clamp(1.0 - (rec["num_fin"] / max(1.0, rec["num_part"])), 0.0, 0.85)

        intensity = clamp(
            0.52 * power_ratio
            + 0.16 * climb_stress
            + 0.08 * thermal_stress
            + 0.06 * wind_stress
            + 0.10 * front_effort
            + 0.08 * attrition,
            0.48,
            0.96,
        )
        env_stress = clamp(0.45 * climb_stress + 0.25 * thermal_stress + 0.15 * wind_stress + 0.15 * attrition)

        avg_hr = hr_max * clamp(0.56 + 0.37 * intensity + rng.gauss(0.0, 0.015), 0.58, 0.94)
        max_hr = min(hr_max, avg_hr + rng.uniform(10.0, 22.0) + 6.0 * climb_stress)

        x_pro = normalize_features(avg_hr, max_hr, rec["dist_km"], dur_min, rec["speed_kmh"], calories_kcal, age)
        y_pro = compute_physiological_targets(x_pro, env_stress, rng)
        dataset.append((x_pro, y_pro))

        # --- 2. Amateur / Health Connect-scaled counterpart grounded in real terrain & weather ---
        amateur_age = rng.randint(20, 58)
        amateur_hr_max = max(120.0, 208.0 - 0.7 * amateur_age)
        regime = idx % 8

        # Scale real gradient & weather slightly for everyday rides on the same terrain class
        eff_grad = clamp(rec["avg_grad"] * rng.uniform(0.5, 1.15), 0.0, 8.5)
        eff_wind = rec["wind_kmh"] * rng.uniform(0.5, 1.0)

        if regime in (0, 1):
            # Recovery spin (Z1-Z2)
            a_dur_min = rng.uniform(25.0, 55.0)
            a_speed = rng.uniform(17.0, 22.5)
            a_hr_frac = rng.uniform(0.55, 0.67)
            a_hr_peak_add = rng.uniform(8.0, 16.0)
        elif regime in (2, 3, 4):
            # Endurance ride (Z2-Z3)
            a_dur_min = rng.uniform(50.0, 125.0)
            a_speed = rng.uniform(22.0, 28.5)
            a_hr_frac = rng.uniform(0.68, 0.79)
            a_hr_peak_add = rng.uniform(12.0, 22.0)
        elif regime in (5, 6):
            # Tempo / sweet-spot ride (Z3-Z4)
            a_dur_min = rng.uniform(55.0, 120.0)
            a_speed = rng.uniform(27.0, 33.5)
            a_hr_frac = rng.uniform(0.79, 0.88)
            a_hr_peak_add = rng.uniform(10.0, 20.0)
        else:
            # Threshold climb / hard amateur effort (Z4-Z5)
            a_dur_min = rng.uniform(60.0, 150.0)
            a_speed = rng.uniform(28.5, 36.5)
            a_hr_frac = rng.uniform(0.87, 0.95)
            a_hr_peak_add = rng.uniform(8.0, 16.0)

        a_dist_km = clamp(a_speed * (a_dur_min / 60.0), 10.0, 75.0)
        a_dur_min = (a_dist_km / a_speed) * 60.0
        a_power_w = compute_mechanical_power_w(
            speed_kmh=a_speed,
            avg_gradient_pct=eff_grad,
            wind_speed_kmh=eff_wind,
            temperature_c=rec["temp_c"],
            total_mass_kg=82.0,
            cda=0.36,
        )
        # Blend physics power with physiological intensity floor/ceiling for realistic amateur calories
        a_cals = (a_power_w * (a_dur_min * 60.0)) / METABOLIC_EFFICIENCY / JOULES_PER_KCAL
        a_cals = clamp(a_cals, a_dur_min * 5.0, a_dur_min * 18.0)

        a_avg_hr = clamp(amateur_hr_max * a_hr_frac, 105.0, min(182.0, amateur_hr_max - 4.0))
        a_max_hr = min(amateur_hr_max, a_avg_hr + a_hr_peak_add)

        a_env_stress = clamp(0.40 * (eff_grad / 8.0) + 0.35 * thermal_stress + 0.25 * wind_stress)
        x_am = normalize_features(a_avg_hr, a_max_hr, a_dist_km, a_dur_min, a_speed, a_cals, amateur_age)
        y_am = compute_physiological_targets(x_am, a_env_stress, rng)
        dataset.append((x_am, y_am))

    # --- 3. Boundary anchors (zero activity & very light spins) ---
    for i in range(180):
        age = rng.randint(18, 60)
        if i < 90:
            x_zero = normalize_features(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, age)
            y_zero = compute_physiological_targets(x_zero, 0.0, rng)
            dataset.append((x_zero, y_zero))
        else:
            dur = rng.uniform(8.0, 25.0)
            spd = rng.uniform(11.0, 17.5)
            dist = spd * (dur / 60.0)
            avg_hr = rng.uniform(86.0, 110.0)
            max_hr = avg_hr + rng.uniform(6.0, 14.0)
            cals = dur * rng.uniform(4.0, 6.2)
            x_light = normalize_features(avg_hr, max_hr, dist, dur, spd, cals, age)
            y_light = compute_physiological_targets(x_light, 0.05, rng)
            dataset.append((x_light, y_light))

    return dataset


def init_matrix(rows: int, cols: int, scale: float, rng: random.Random) -> list[list[float]]:
    return [[rng.gauss(0.0, scale) for _ in range(cols)] for _ in range(rows)]


def zeros_matrix(rows: int, cols: int) -> list[list[float]]:
    return [[0.0 for _ in range(cols)] for _ in range(rows)]


def forward_raw(
    x: list[float],
    w1: list[list[float]],
    b1: list[float],
    w2: list[list[float]],
    b2: list[float],
    w3: list[list[float]],
    b3: list[float],
) -> list[float]:
    a1 = [relu(b1[j] + sum(w1[j][i] * x[i] for i in range(6))) for j in range(12)]
    a2 = [relu(b2[k] + sum(w2[k][j] * a1[j] for j in range(12))) for k in range(6)]
    return [sigmoid(b3[m] + sum(w3[m][k] * a2[k] for k in range(6))) for m in range(4)]


def evaluate_split(
    split: list[tuple[list[float], list[float]]],
    w1: list[list[float]],
    b1: list[float],
    w2: list[list[float]],
    b2: list[float],
    w3: list[list[float]],
    b3: list[float],
) -> tuple[float, float]:
    sq_err = 0.0
    abs_effort_err = 0.0
    for x, target in split:
        y_hat = forward_raw(x, w1, b1, w2, b2, w3, b3)
        for m in range(4):
            err = y_hat[m] - target[m]
            sq_err += err * err
        abs_effort_err += abs(y_hat[0] - target[0]) * 100.0
    mse = sq_err / (len(split) * 4)
    mae_effort = abs_effort_err / len(split)
    return mse, mae_effort


def train_mlp(
    train_set: list[tuple[list[float], list[float]]],
    val_set: list[tuple[list[float], list[float]]],
    rows_scanned: int,
    valid_rows_filtered: int,
    rng: random.Random,
) -> dict:
    in_dim, h1_dim, h2_dim, out_dim = 6, 12, 6, 4

    # He initialization for ReLU layers, Xavier for Sigmoid output layer
    w1 = init_matrix(h1_dim, in_dim, math.sqrt(2.0 / in_dim), rng)
    b1 = [0.05 for _ in range(h1_dim)]
    w2 = init_matrix(h2_dim, h1_dim, math.sqrt(2.0 / h1_dim), rng)
    b2 = [0.05 for _ in range(h2_dim)]
    w3 = init_matrix(out_dim, h2_dim, math.sqrt(1.0 / h2_dim), rng)
    b3 = [0.0 for _ in range(out_dim)]

    vw1 = zeros_matrix(h1_dim, in_dim)
    vb1 = [0.0 for _ in range(h1_dim)]
    vw2 = zeros_matrix(h2_dim, h1_dim)
    vb2 = [0.0 for _ in range(h2_dim)]
    vw3 = zeros_matrix(out_dim, h2_dim)
    vb3 = [0.0 for _ in range(out_dim)]

    indices = list(range(len(train_set)))
    train_mse = 0.0

    for epoch in range(EPOCHS):
        rng.shuffle(indices)
        lr = LEARNING_RATE / (1.0 + 0.005 * epoch)
        total_sq_error = 0.0

        for start in range(0, len(indices), BATCH_SIZE):
            batch_idx = indices[start : start + BATCH_SIZE]
            bsz = len(batch_idx)

            gw1 = zeros_matrix(h1_dim, in_dim)
            gb1 = [0.0 for _ in range(h1_dim)]
            gw2 = zeros_matrix(h2_dim, h1_dim)
            gb2 = [0.0 for _ in range(h2_dim)]
            gw3 = zeros_matrix(out_dim, h2_dim)
            gb3 = [0.0 for _ in range(out_dim)]

            for idx in batch_idx:
                x, target = train_set[idx]

                z1 = [b1[j] + sum(w1[j][i] * x[i] for i in range(in_dim)) for j in range(h1_dim)]
                a1 = [relu(v) for v in z1]

                z2 = [b2[k] + sum(w2[k][j] * a1[j] for j in range(h1_dim)) for k in range(h2_dim)]
                a2 = [relu(v) for v in z2]

                z3 = [b3[m] + sum(w3[m][k] * a2[k] for k in range(h2_dim)) for m in range(out_dim)]
                y_hat = [sigmoid(v) for v in z3]

                d3 = [0.0] * out_dim
                for m in range(out_dim):
                    err = y_hat[m] - target[m]
                    total_sq_error += err * err
                    d3[m] = (2.0 / out_dim) * err * y_hat[m] * (1.0 - y_hat[m])
                    gb3[m] += d3[m]
                    for k in range(h2_dim):
                        gw3[m][k] += d3[m] * a2[k]

                d2 = [0.0] * h2_dim
                for k in range(h2_dim):
                    if z2[k] > 0.0:
                        s = sum(w3[m][k] * d3[m] for m in range(out_dim))
                        d2[k] = s
                        gb2[k] += s
                        for j in range(h1_dim):
                            gw2[k][j] += s * a1[j]

                for j in range(h1_dim):
                    if z1[j] > 0.0:
                        s = sum(w2[k][j] * d2[k] for k in range(h2_dim))
                        gb1[j] += s
                        for i in range(in_dim):
                            gw1[j][i] += s * x[i]

            inv_b = 1.0 / bsz

            for m in range(out_dim):
                vb3[m] = MOMENTUM * vb3[m] - lr * (gb3[m] * inv_b)
                b3[m] += vb3[m]
                for k in range(h2_dim):
                    vw3[m][k] = MOMENTUM * vw3[m][k] - lr * (gw3[m][k] * inv_b)
                    w3[m][k] += vw3[m][k]

            for k in range(h2_dim):
                vb2[k] = MOMENTUM * vb2[k] - lr * (gb2[k] * inv_b)
                b2[k] += vb2[k]
                for j in range(h1_dim):
                    vw2[k][j] = MOMENTUM * vw2[k][j] - lr * (gw2[k][j] * inv_b)
                    w2[k][j] += vw2[k][j]

            for j in range(h1_dim):
                vb1[j] = MOMENTUM * vb1[j] - lr * (gb1[j] * inv_b)
                b1[j] += vb1[j]
                for i in range(in_dim):
                    vw1[j][i] = MOMENTUM * vw1[j][i] - lr * (gw1[j][i] * inv_b)
                    w1[j][i] += vw1[j][i]

        train_mse = total_sq_error / (len(train_set) * out_dim)
        if (epoch + 1) % 60 == 0 or epoch == 0:
            val_mse_ep, val_mae_ep = evaluate_split(val_set, w1, b1, w2, b2, w3, b3)
            print(
                f"Epoch {epoch + 1:3d}/{EPOCHS} | "
                f"Train MSE = {train_mse:.6f} | Val MSE = {val_mse_ep:.6f} | "
                f"Val MAE(Effort) = {val_mae_ep:.2f} pts"
            )

    final_train_mse, _ = evaluate_split(train_set, w1, b1, w2, b2, w3, b3)
    final_val_mse, final_val_mae = evaluate_split(val_set, w1, b1, w2, b2, w3, b3)

    def round_mat(mat: list[list[float]]) -> list[list[float]]:
        return [[round(v, 6) for v in row] for row in mat]

    def round_vec(vec: list[float]) -> list[float]:
        return [round(v, 6) for v in vec]

    return {
        "architecture": "MLP 6->12(ReLU)->6(ReLU)->4(Sigmoid)",
        "datasetSource": "cycling_master_dataset.csv",
        "rowsScanned": rows_scanned,
        "validRowsFiltered": valid_rows_filtered,
        "trainedSamples": len(train_set),
        "validationSamples": len(val_set),
        "epochs": EPOCHS,
        "trainMse": round(final_train_mse, 6),
        "valMse": round(final_val_mse, 6),
        "valMaeEffort": round(final_val_mae, 3),
        "finalMse": round(final_val_mse, 6),
        "normalization": {
            "hrRestFloor": HR_REST_FLOOR,
            "maxDistanceKm": MAX_DISTANCE_KM,
            "maxDurationMinutes": MAX_DURATION_MIN,
            "maxSpeedKmh": MAX_SPEED_KMH,
            "maxCaloriesKcal": MAX_CALORIES_KCAL,
        },
        "weights": {
            "w1": round_mat(w1),
            "b1": round_vec(b1),
            "w2": round_mat(w2),
            "b2": round_vec(b2),
            "w3": round_mat(w3),
            "b3": round_vec(b3),
        },
    }


def forward_check(model: dict, x: list[float]) -> list[float]:
    w = model["weights"]
    return forward_raw(x, w["w1"], w["b1"], w["w2"], w["b2"], w["w3"], w["b3"])


def main() -> None:
    script_dir = os.path.dirname(os.path.abspath(__file__))
    default_dataset = os.path.normpath(
        os.path.join(script_dir, "..", "..", "archive", "cycling_master_dataset.csv")
    )
    default_output = os.path.normpath(
        os.path.join(script_dir, "..", "app", "src", "main", "assets", "cycling_effort_model.json")
    )

    parser = argparse.ArgumentParser(description="Train CycleHealth on-device MLP from real cycling dataset.")
    parser.add_argument("--dataset", default=default_dataset, help="Path to cycling_master_dataset.csv")
    parser.add_argument("--output", default=default_output, help="Path to output cycling_effort_model.json")
    args = parser.parse_args()

    t0 = time.perf_counter()
    rng = random.Random(SEED)

    print(f"Streaming dataset: {args.dataset}")
    sampled_rows, rows_scanned, valid_rows_filtered, stratum_seen = stream_stratified_rows(
        args.dataset, STRATUM_CAP, rng
    )
    t_stream = time.perf_counter() - t0
    print(
        f"Scanned {rows_scanned:,} rows -> {valid_rows_filtered:,} valid finished rows "
        f"in {t_stream:.2f}s"
    )
    print(f"Strata valid counts: {stratum_seen} | Sampled real rows: {len(sampled_rows):,}")

    all_samples = build_training_samples(sampled_rows, rng)
    rng.shuffle(all_samples)
    split_idx = int(len(all_samples) * 0.80)
    train_set = all_samples[:split_idx]
    val_set = all_samples[split_idx:]
    print(f"Prepared {len(all_samples):,} samples -> train={len(train_set):,}, val={len(val_set):,}\n")

    model = train_mlp(train_set, val_set, rows_scanned, valid_rows_filtered, rng)

    os.makedirs(os.path.dirname(args.output), exist_ok=True)
    with open(args.output, "w", encoding="utf-8") as f:
        json.dump(model, f, indent=2)

    elapsed_total = time.perf_counter() - t0
    print(f"\nSaved trained model to: {args.output}")
    print(
        f"Train MSE: {model['trainMse']:.6f} | Val MSE: {model['valMse']:.6f} | "
        f"Val MAE(Effort): {model['valMaeEffort']:.2f} pts | Total time: {elapsed_total:.2f}s"
    )

    scenarios = [
        ("Zero input", normalize_features(0, 0, 0, 0, 0, 0, 25)),
        ("Recovery spin", normalize_features(115, 130, 12.0, 38.0, 19.0, 260.0, 25)),
        ("Endurance ride", normalize_features(142, 162, 34.0, 78.0, 26.2, 740.0, 25)),
        ("Tempo ride", normalize_features(160, 178, 45.0, 90.0, 30.0, 1150.0, 25)),
        ("Threshold climb", normalize_features(176, 190, 56.0, 118.0, 32.5, 1680.0, 25)),
    ]
    print("\nSanity predictions:")
    efforts = []
    for name, feats in scenarios:
        y = forward_check(model, feats)
        effort = round(y[0] * 100)
        fatigue = round(y[1] * 100)
        recovery_h = round(4 + y[1] * 44)
        cadence = round(65 + y[2] * 35)
        readiness = round(15 + y[3] * 85)
        efforts.append(effort)
        print(
            f"  {name:16s} -> effort={effort:3d}, fatigue={fatigue:3d}%, "
            f"recovery={recovery_h:2d}h, cadence={cadence:2d} RPM, readiness={readiness:3d}"
        )

    assert model["valMse"] < 0.015, f"Validation MSE too high: {model['valMse']}"
    assert efforts[0] < efforts[1] < efforts[2] < efforts[3] < efforts[4], (
        f"Non-monotonic effort bands: {efforts}"
    )


if __name__ == "__main__":
    main()
