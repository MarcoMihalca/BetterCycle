#!/usr/bin/env python3
"""
Generator PowerPoint (.pptx) pentru prezentarea CycleHealth (Calcul Mobil — UTCN).
Tema: Light Operate-mode, aliniata vizual cu aplicatia CycleHealth.
Format: 16:9 widescreen, 9 slide-uri (~5 minute) + Speaker Notes scurte si la obiect.
"""

import os
from PIL import Image
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.util import Inches, Pt


# Paleta CycleHealth (Light Theme)
BG_CANVAS = RGBColor(0xF8, 0xF9, 0xFA)      # Warm alabaster
SURFACE = RGBColor(0xFF, 0xFF, 0xFF)        # Crisp white
BORDER = RGBColor(0xE2, 0xE8, 0xF0)         # Subtle hairline slate
TEAL = RGBColor(0x0F, 0x76, 0x6E)           # Clinical teal primary
TEAL_SOFT = RGBColor(0xE6, 0xF4, 0xF1)      # Soft teal badge bg
ROSE = RGBColor(0xBE, 0x12, 0x3C)           # Heart-rate semantic rose
ROSE_SOFT = RGBColor(0xFD, 0xF2, 0xF4)      # Soft rose bg
INK_PRIMARY = RGBColor(0x0F, 0x17, 0x2A)    # Deep slate ink
INK_SECONDARY = RGBColor(0x47, 0x55, 0x69)  # Muted slate ink
INK_MUTED = RGBColor(0x64, 0x74, 0x8B)      # Footer / caption ink

FONT_NAME = "Segoe UI"
SLIDE_W = Inches(13.333)
SLIDE_H = Inches(7.5)

ROOT_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SCREENSHOTS_DIR = os.path.join(ROOT_DIR, "docs", "screenshots")
OUT_PATH = os.path.join(os.path.dirname(__file__), "CycleHealth_Prezentare_Calcul_Mobil.pptx")


def set_slide_bg(slide, color=BG_CANVAS):
    bg = slide.background
    fill = bg.fill
    fill.solid()
    fill.fore_color.rgb = color


def add_rect(slide, left, top, width, height, fill_color=SURFACE, border_color=BORDER, radius=0.06):
    shape = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, left, top, width, height)
    shape.adjustments[0] = radius
    shape.fill.solid()
    shape.fill.fore_color.rgb = fill_color
    if border_color is not None:
        shape.line.color.rgb = border_color
        shape.line.width = Pt(1.0)
    else:
        shape.line.fill.background()
    shape.shadow.inherit = False
    return shape


def add_top_accent(slide):
    bar = slide.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0), Inches(0), SLIDE_W, Inches(0.08))
    bar.fill.solid()
    bar.fill.fore_color.rgb = TEAL
    bar.line.fill.background()
    bar.shadow.inherit = False


def add_header(slide, title, subtitle=None, slide_num=None, total_slides=9):
    add_top_accent(slide)
    tb = slide.shapes.add_textbox(Inches(0.65), Inches(0.32), Inches(10.8), Inches(0.65))
    tf = tb.text_frame
    tf.word_wrap = True
    tf.margin_left = tf.margin_top = tf.margin_right = tf.margin_bottom = 0
    p = tf.paragraphs[0]
    p.text = title
    p.font.name = FONT_NAME
    p.font.size = Pt(26)
    p.font.bold = True
    p.font.color.rgb = INK_PRIMARY

    if subtitle:
        p2 = tf.add_paragraph()
        p2.text = subtitle
        p2.font.name = FONT_NAME
        p2.font.size = Pt(13)
        p2.font.color.rgb = INK_SECONDARY
        p2.space_before = Pt(2)

    # Footer
    ft = slide.shapes.add_textbox(Inches(0.65), Inches(7.05), Inches(9.5), Inches(0.3))
    ftf = ft.text_frame
    ftf.margin_left = ftf.margin_top = ftf.margin_right = ftf.margin_bottom = 0
    fp = ftf.paragraphs[0]
    fp.text = "CycleHealth  ·  Calcul Mobil (UTCN)  ·  Mihalca Marco Alexis Dimitri"
    fp.font.name = FONT_NAME
    fp.font.size = Pt(9.5)
    fp.font.color.rgb = INK_MUTED

    if slide_num is not None:
        nt = slide.shapes.add_textbox(Inches(11.6), Inches(7.05), Inches(1.1), Inches(0.3))
        ntf = nt.text_frame
        ntf.margin_left = ntf.margin_top = ntf.margin_right = ntf.margin_bottom = 0
        np = ntf.paragraphs[0]
        np.text = f"{slide_num} / {total_slides}"
        np.alignment = PP_ALIGN.RIGHT
        np.font.name = FONT_NAME
        np.font.size = Pt(9.5)
        np.font.bold = True
        np.font.color.rgb = TEAL


def add_bullets(slide, left, top, width, height, items, font_size=14.5, space_after=10):
    tb = slide.shapes.add_textbox(left, top, width, height)
    tf = tb.text_frame
    tf.word_wrap = True
    tf.margin_left = tf.margin_top = tf.margin_right = tf.margin_bottom = 0
    for idx, (lead, body) in enumerate(items):
        p = tf.paragraphs[0] if idx == 0 else tf.add_paragraph()
        p.space_after = Pt(space_after)
        p.line_spacing = 1.22

        r_dot = p.add_run()
        r_dot.text = "▪  "
        r_dot.font.name = FONT_NAME
        r_dot.font.size = Pt(font_size)
        r_dot.font.bold = True
        r_dot.font.color.rgb = TEAL

        if lead:
            r_lead = p.add_run()
            r_lead.text = lead + " "
            r_lead.font.name = FONT_NAME
            r_lead.font.size = Pt(font_size)
            r_lead.font.bold = True
            r_lead.font.color.rgb = INK_PRIMARY

        r_body = p.add_run()
        r_body.text = body
        r_body.font.name = FONT_NAME
        r_body.font.size = Pt(font_size)
        r_body.font.color.rgb = INK_SECONDARY
    return tb


def add_framed_screenshot(slide, img_name, left, top, max_w, max_h):
    img_path = os.path.join(SCREENSHOTS_DIR, img_name)
    with Image.open(img_path) as im:
        iw, ih = im.size
    aspect = iw / ih

    # Fit inside (max_w - padding, max_h - padding)
    pad = Inches(0.14)
    avail_w = max_w - 2 * pad
    avail_h = max_h - 2 * pad

    if (avail_w / avail_h) > aspect:
        pic_h = avail_h
        pic_w = pic_h * aspect
    else:
        pic_w = avail_w
        pic_h = pic_w / aspect

    frame_w = pic_w + 2 * pad
    frame_h = pic_h + 2 * pad
    frame_left = left + (max_w - frame_w) / 2
    frame_top = top + (max_h - frame_h) / 2

    add_rect(slide, frame_left, frame_top, frame_w, frame_h, fill_color=SURFACE, border_color=BORDER, radius=0.04)
    slide.shapes.add_picture(img_path, frame_left + pad, frame_top + pad, width=pic_w, height=pic_h)


def set_notes(slide, text):
    notes_slide = slide.notes_slide
    tf = notes_slide.notes_text_frame
    tf.text = text.strip()


def add_badge(slide, left, top, width, height, text, bg=TEAL_SOFT, fg=TEAL):
    box = add_rect(slide, left, top, width, height, fill_color=bg, border_color=None, radius=0.35)
    tf = box.text_frame
    tf.vertical_anchor = MSO_ANCHOR.MIDDLE
    tf.margin_left = tf.margin_right = Inches(0.12)
    tf.margin_top = tf.margin_bottom = Inches(0.02)
    p = tf.paragraphs[0]
    p.text = text
    p.alignment = PP_ALIGN.CENTER
    p.font.name = FONT_NAME
    p.font.size = Pt(11)
    p.font.bold = True
    p.font.color.rgb = fg
    return box


def add_card_title(slide, left, top, width, title, color=INK_PRIMARY, size=16):
    tb = slide.shapes.add_textbox(left, top, width, Inches(0.38))
    tf = tb.text_frame
    tf.margin_left = tf.margin_top = tf.margin_right = tf.margin_bottom = 0
    p = tf.paragraphs[0]
    p.text = title
    p.font.name = FONT_NAME
    p.font.size = Pt(size)
    p.font.bold = True
    p.font.color.rgb = color


def build_presentation():
    prs = Presentation()
    prs.slide_width = SLIDE_W
    prs.slide_height = SLIDE_H
    blank = prs.slide_layouts[6]

    # =========================================================================
    # SLIDE 1: TITLU
    # =========================================================================
    s1 = prs.slides.add_slide(blank)
    set_slide_bg(s1)
    add_top_accent(s1)

    add_badge(s1, Inches(0.75), Inches(0.95), Inches(3.35), Inches(0.38), "CALCUL MOBIL  ·  UTCN  ·  ANUL IV")

    tb = s1.shapes.add_textbox(Inches(0.75), Inches(1.55), Inches(6.6), Inches(2.5))
    tf = tb.text_frame
    tf.word_wrap = True
    tf.margin_left = tf.margin_top = tf.margin_right = tf.margin_bottom = 0
    p = tf.paragraphs[0]
    p.text = "CycleHealth"
    p.font.name = FONT_NAME
    p.font.size = Pt(46)
    p.font.bold = True
    p.font.color.rgb = INK_PRIMARY

    p2 = tf.add_paragraph()
    p2.text = "Telemetrie de ciclism din Google Health Connect,\nModel ML On-Device & Antrenor AI"
    p2.font.name = FONT_NAME
    p2.font.size = Pt(20)
    p2.font.color.rgb = TEAL
    p2.space_before = Pt(12)
    p2.line_spacing = 1.25

    # Metadata panel
    add_rect(s1, Inches(0.75), Inches(4.55), Inches(6.4), Inches(2.1), fill_color=SURFACE, border_color=BORDER, radius=0.06)
    mt = s1.shapes.add_textbox(Inches(1.05), Inches(4.8), Inches(5.8), Inches(1.65))
    mtf = mt.text_frame
    mtf.word_wrap = True
    mtf.margin_left = mtf.margin_top = mtf.margin_right = mtf.margin_bottom = 0
    meta_rows = [
        ("Student:", "Mihalca Marco Alexis Dimitri"),
        ("Specializare:", "Calculatoare — Anul IV, UTCN"),
        ("Disciplina:", "Calcul Mobil"),
        ("Platformă:", "Android (Kotlin · Jetpack Compose · Material 3)"),
    ]
    for i, (k, v) in enumerate(meta_rows):
        mp = mtf.paragraphs[0] if i == 0 else mtf.add_paragraph()
        mp.space_after = Pt(6)
        rk = mp.add_run()
        rk.text = f"{k}  "
        rk.font.name = FONT_NAME
        rk.font.size = Pt(13)
        rk.font.bold = True
        rk.font.color.rgb = INK_MUTED
        rv = mp.add_run()
        rv.text = v
        rv.font.name = FONT_NAME
        rv.font.size = Pt(13.5)
        rv.font.bold = (i == 0)
        rv.font.color.rgb = INK_PRIMARY

    add_framed_screenshot(s1, "01_ciclism_dashboard.png", Inches(7.55), Inches(0.65), Inches(5.15), Inches(6.2))
    set_notes(
        s1,
        "• Salut, sunt Mihalca Marco Alexis Dimitri, student în anul 4 la Calculatoare.\n"
        "• Prezint CycleHealth — o aplicație Android nativă pentru ciclism care combină date reale din Google Health Connect, un model ML rulat 100% on-device și un antrenor AI bazat pe Gemini.\n"
        "• Durată: ~5 minute (30s / slide)."
    )

    # =========================================================================
    # SLIDE 2: CONTEXT, PROBLEMA & OBIECTIVE
    # =========================================================================
    s2 = prs.slides.add_slide(blank)
    set_slide_bg(s2)
    add_header(s2, "Context, Problemă & Obiective", "De ce o aplicație simplă, locală și explicabilă pentru ciclism?", 2)

    # Left card: Problema
    add_rect(s2, Inches(0.65), Inches(1.35), Inches(5.8), Inches(5.35), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_badge(s2, Inches(0.95), Inches(1.65), Inches(1.7), Inches(0.34), "PROBLEMA", bg=ROSE_SOFT, fg=ROSE)
    add_card_title(s2, Inches(0.95), Inches(2.15), Inches(5.2), "Date brute, fără context fiziologic")
    add_bullets(
        s2, Inches(0.95), Inches(2.65), Inches(5.2), Inches(3.8),
        [
            ("Statistici izolate:", "Majoritatea aplicațiilor afișează doar km și puls, fără estimarea reală a efortului sau a oboselii acumulate."),
            ("Complexitate inutilă:", "Interfețe încărcate, greu de citit rapid înainte sau după o tură de bicicletă."),
            ("Confidențialitate:", "Datele de sănătate sunt frecvent trimise în cloud pentru procesare de bază."),
        ],
        font_size=14.5, space_after=14
    )

    # Right card: Solutia
    add_rect(s2, Inches(6.85), Inches(1.35), Inches(5.8), Inches(5.35), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_badge(s2, Inches(7.15), Inches(1.65), Inches(2.4), Inches(0.34), "SOLUȚIA CYCLEHEALTH", bg=TEAL_SOFT, fg=TEAL)
    add_card_title(s2, Inches(7.15), Inches(2.15), Inches(5.2), "Trei piloni simpli, integrați nativ")
    add_bullets(
        s2, Inches(7.15), Inches(2.65), Inches(5.2), Inches(3.8),
        [
            ("Google Health Connect:", "Citire reală on-device (distanță, viteză, timp, puls, calorii, pași, sesiuni ciclism) fără API keys de sănătate."),
            ("ML 100% On-Device:", "Rețea neuronală MLP antrenată pe 806.189 curse reale; rulează local (< 1 ms), fără internet."),
            ("Antrenor AI Contextual:", "Google AI Studio (Gemini 2.5 Flash) ghidat de un fișier Markdown editabil, ancorat în cifrele reale."),
        ],
        font_size=14.5, space_after=14
    )
    set_notes(
        s2,
        "• Problema: cicliștii amatori văd cifre brute, dar nu știu cât de tare au forțat sau câtă recuperare le trebuie.\n"
        "• Soluția: o aplicație simplă cu 3 piloni — Health Connect pentru date reale, ML local pentru efort/oboseală și Gemini pentru recomandări scurte pe cifrele tale."
    )

    # =========================================================================
    # SLIDE 3: ARHITECTURA & CUM FUNCTIONEAZA (NON-TEHNIC / AERISIT)
    # =========================================================================
    s3 = prs.slides.add_slide(blank)
    set_slide_bg(s3)
    add_header(s3, "Cum funcționează CycleHealth", "Arhitectură simplă pe 3 niveluri — ușor de înțeles și de extins", 3)

    # Layer 1: UI
    add_rect(s3, Inches(0.65), Inches(1.35), Inches(12.0), Inches(1.05), fill_color=SURFACE, border_color=TEAL, radius=0.08)
    add_card_title(s3, Inches(0.95), Inches(1.50), Inches(11.4), "1. Interfața utilizatorului — 3 ecrane clare", color=TEAL, size=15.5)
    t_ui = s3.shapes.add_textbox(Inches(0.95), Inches(1.88), Inches(11.4), Inches(0.4))
    p_ui = t_ui.text_frame.paragraphs[0]
    p_ui.text = "Ciclism (rezumatul turelor)   ·   Analiză ML (efort, oboseală & simulare)   ·   Antrenor AI (recomandări în română)"
    p_ui.font.name = FONT_NAME
    p_ui.font.size = Pt(13.5)
    p_ui.font.color.rgb = INK_SECONDARY

    # Layer 2: Coordonator
    add_rect(s3, Inches(2.15), Inches(2.65), Inches(9.0), Inches(0.95), fill_color=TEAL_SOFT, border_color=TEAL, radius=0.10)
    add_card_title(s3, Inches(2.45), Inches(2.77), Inches(8.4), "2. Logica aplicației (coordonator central)", color=TEAL, size=15)
    t_vm = s3.shapes.add_textbox(Inches(2.45), Inches(3.12), Inches(8.4), Inches(0.35))
    p_vm = t_vm.text_frame.paragraphs[0]
    p_vm.text = "Sincronizează datele reale, separă simulările de valorile din telefon și actualizează ecranele instant."
    p_vm.font.name = FONT_NAME
    p_vm.font.size = Pt(12.5)
    p_vm.font.color.rgb = INK_PRIMARY

    # Layer 3: 3 modules side by side
    cols = [
        ("Date", "Google Health Connect", [
            ("Telemetrie reală:", "Preia direct de pe telefon distanța, viteza, pulsul, caloriile și turele de ciclism."),
            ("Confidențialitate:", "Accesul se face doar cu permisiunea utilizatorului, fără conturi externe."),
        ]),
        ("ML Local", "Evaluare Efort", [
            ("Antrenat pe date reale:", "Model calibrat pe peste 800.000 de înregistrări de ciclism."),
            ("100% pe telefon:", "Estimează efortul, oboseala și recuperarea local (< 1 ms), fără internet."),
        ]),
        ("AI Coach", "Google Gemini", [
            ("Sfaturi pe cifrele tale:", "Primește automat rezumatul turei și scorul de efort calculat local."),
            ("Comportament clar:", "Răspunde concis în română, ghidat de un fișier de reguli ușor de editat."),
        ]),
    ]
    for idx, (tag, title, items) in enumerate(cols):
        cx = Inches(0.65 + idx * 4.1)
        add_rect(s3, cx, Inches(3.9), Inches(3.8), Inches(2.35), fill_color=SURFACE, border_color=BORDER, radius=0.06)
        add_badge(s3, cx + Inches(0.2), Inches(4.08), Inches(1.05), Inches(0.3), tag, bg=TEAL_SOFT, fg=TEAL)
        add_card_title(s3, cx + Inches(1.35), Inches(4.08), Inches(2.3), title, size=14)
        add_bullets(s3, cx + Inches(0.2), Inches(4.55), Inches(3.4), Inches(1.6), items, font_size=12, space_after=8)

    # Bottom tech strip
    add_rect(s3, Inches(0.65), Inches(6.42), Inches(12.0), Inches(0.45), fill_color=SURFACE, border_color=BORDER, radius=0.15)
    ts = s3.shapes.add_textbox(Inches(0.85), Inches(6.51), Inches(11.6), Inches(0.3))
    ps = ts.text_frame.paragraphs[0]
    ps.alignment = PP_ALIGN.CENTER
    ps.text = "Tehnologii principale:   Android (Kotlin)  ·  Jetpack Compose  ·  Google Health Connect  ·  Model ML on-device  ·  Google Gemini"
    ps.font.name = FONT_NAME
    ps.font.size = Pt(11.5)
    ps.font.bold = True
    ps.font.color.rgb = INK_SECONDARY

    set_notes(
        s3,
        "• Aplicația e organizată simplu pe 3 niveluri: interfața cu 3 tab-uri, un coordonator central și 3 module independente.\n"
        "• Health Connect aduce datele reale de pe telefon, modelul ML estimează efortul local fără internet, iar Gemini transformă cifrele în recomandări scurte în română."
    )

    # =========================================================================
    # SLIDE 4: GOOGLE HEALTH CONNECT
    # =========================================================================
    s4 = prs.slides.add_slide(blank)
    set_slide_bg(s4)
    add_header(s4, "Integrarea Google Health Connect", "Citire reală de telemetrie pe dispozitiv (fără cont cloud sau API keys)", 4)

    add_rect(s4, Inches(0.65), Inches(1.35), Inches(6.55), Inches(5.4), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_card_title(s4, Inches(0.95), Inches(1.6), Inches(5.95), "Cum funcționează colectarea datelor")
    add_bullets(
        s4, Inches(0.95), Inches(2.15), Inches(5.95), Inches(4.4),
        [
            ("Permisiuni granulare:", "Cere la onboarding strict 5 permisiuni READ (Pași, Puls, Calorii, Distanță, Sesiuni); WRITE se cere doar la cerere pentru testare pe emulator."),
            ("API oficial AndroidX:", "aggregate() pentru totaluri exacte și readRecords() pentru eșantioane de puls și sesiuni de ciclism (Azi vs. 7 zile)."),
            ("Telemetrie de ciclism:", "Calculează viteza medie (km/h), durata totală pe bicicletă și zona cardiacă Tanaka (Z1–Z5)."),
            ("Conformitate Android 14+:", "Include PrivacyRationaleActivity obligatoriu + tratarea tuturor stărilor (indisponibil, permisiuni parțiale, date goale)."),
            ("Testabil pe Emulator:", "Helper oficial insertRecords() care scrie o tură realistă (Feleacu, 24,6 km) direct în Health Connect."),
        ],
        font_size=13.5, space_after=11
    )

    add_framed_screenshot(s4, "01_ciclism_dashboard.png", Inches(7.5), Inches(1.25), Inches(5.15), Inches(5.55))
    set_notes(
        s4,
        "• Datele vin 100% real din Google Health Connect, integrat nativ în Android 14+.\n"
        "• Pe emulator am folosit API-ul oficial insertRecords() ca să scriem o tură de ciclism (Feleacu, 24,6 km, 58 min), pe care aplicația o citește apoi real."
    )

    # =========================================================================
    # SLIDE 5: MODELUL ML ON-DEVICE (DATASET REAL)
    # =========================================================================
    s5 = prs.slides.add_slide(blank)
    set_slide_bg(s5)
    add_header(s5, "Modelul ML On-Device — Antrenat pe Date Reale", "Rețea neuronală MLP 6 → 12 (ReLU) → 6 (ReLU) → 4 (Sigmoid) rulată 100% local", 5)

    # Top 4 KPI boxes
    kpis = [
        ("806.189", "Înregistrări scanate", "cycling_master_dataset.csv"),
        ("654.954", "Curse valide filtrate", "4 tipuri de teren (UCI)"),
        ("0,000409", "Val MSE (split 80/20)", "MAE efort: 1,89 puncte"),
        ("< 1 ms", "Inferență on-device", "Kotlin pur · fără internet"),
    ]
    for i, (val, lbl, sub) in enumerate(kpis):
        kx = Inches(0.65 + i * 3.06)
        add_rect(s5, kx, Inches(1.35), Inches(2.82), Inches(1.45), fill_color=SURFACE, border_color=BORDER, radius=0.08)
        kt = s5.shapes.add_textbox(kx + Inches(0.2), Inches(1.5), Inches(2.42), Inches(1.2))
        ktf = kt.text_frame
        ktf.word_wrap = True
        ktf.margin_left = ktf.margin_top = ktf.margin_right = ktf.margin_bottom = 0
        p0 = ktf.paragraphs[0]
        p0.text = val
        p0.font.name = FONT_NAME
        p0.font.size = Pt(24)
        p0.font.bold = True
        p0.font.color.rgb = TEAL
        p1 = ktf.add_paragraph()
        p1.text = lbl
        p1.font.name = FONT_NAME
        p1.font.size = Pt(12)
        p1.font.bold = True
        p1.font.color.rgb = INK_PRIMARY
        p1.space_before = Pt(3)
        p2 = ktf.add_paragraph()
        p2.text = sub
        p2.font.name = FONT_NAME
        p2.font.size = Pt(10.5)
        p2.font.color.rgb = INK_MUTED

    # Left bottom: Pipeline
    add_rect(s5, Inches(0.65), Inches(3.05), Inches(6.25), Inches(3.7), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_card_title(s5, Inches(0.95), Inches(3.25), Inches(5.7), "Pipeline reproducibil (ml/train_effort_model.py)")
    add_bullets(
        s5, Inches(0.95), Inches(3.75), Inches(5.7), Inches(2.8),
        [
            ("Streaming eficient:", "Citește CSV-ul (~340 MB) linie cu linie în Python pur (~11s) și eșantionează stratificat pe flat, hilly, mountainous și mixed."),
            ("Fizică + Fiziologie:", "Derivă puterea mecanică, caloriile, pulsul Tanaka și stresul de efort din viteză, pantă, elevație, vreme și rata de abandon."),
            ("Generalizare amatori:", "Combină profilurile reale cu ture de 10–75 km (4.944 train / 1.236 val, 240 epoci) și exportă ponderile în JSON."),
        ],
        font_size=13, space_after=12
    )

    # Right bottom: Calibration table
    add_rect(s5, Inches(7.15), Inches(3.05), Inches(5.5), Inches(3.7), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_card_title(s5, Inches(7.45), Inches(3.25), Inches(5.0), "Calibrare monotonă pe profiluri de tură")

    tbl_shape = s5.shapes.add_table(5, 4, Inches(7.4), Inches(3.75), Inches(5.0), Inches(2.65))
    tbl = tbl_shape.table
    headers = ["Profil tură", "Efort", "Oboseală", "Cadență"]
    rows_data = [
        ("Recuperare (Z1–Z2)", "31 / 100", "22%", "81 RPM"),
        ("Anduranță (Z2–Z3)", "57 / 100", "45%", "87 RPM"),
        ("Tempo (Z3–Z4)", "72 / 100", "59%", "90 RPM"),
        ("Prag / Cățărare", "85 / 100", "78%", "93 RPM"),
    ]
    col_widths = [Inches(2.05), Inches(1.0), Inches(0.95), Inches(1.0)]
    for c, w in enumerate(col_widths):
        tbl.columns[c].width = w
    for c, h in enumerate(headers):
        cell = tbl.cell(0, c)
        cell.fill.solid()
        cell.fill.fore_color.rgb = TEAL_SOFT
        p = cell.text_frame.paragraphs[0]
        p.text = h
        p.font.name = FONT_NAME
        p.font.size = Pt(11.5)
        p.font.bold = True
        p.font.color.rgb = TEAL
    for r, row in enumerate(rows_data, start=1):
        for c, val in enumerate(row):
            cell = tbl.cell(r, c)
            cell.fill.solid()
            cell.fill.fore_color.rgb = SURFACE if r % 2 == 1 else BG_CANVAS
            p = cell.text_frame.paragraphs[0]
            p.text = val
            p.font.name = FONT_NAME
            p.font.size = Pt(11.5)
            p.font.bold = (c == 1)
            p.font.color.rgb = INK_PRIMARY if c <= 1 else INK_SECONDARY

    set_notes(
        s5,
        "• Modelul ML este un MLP (Multi-Layer Perceptron) — o rețea neuronală clasică cu 6 intrări, 2 straturi ascunse și 4 ieșiri (efort, oboseală, cadență, pregătire), antrenată pe 806.189 curse reale din cycling_master_dataset.csv.\n"
        "• Val MSE (Mean Squared Error — eroarea pătratică medie pe setul de validare, 0–1) măsoară cât de mult greșește modelul pe date nevăzute; 0,000409 înseamnă o eroare foarte mică (~1,89 puncte din 100 la scorul de efort).\n"
        "• Inferența rulează 100% local pe telefon, sub 1 ms, fără conexiune la internet."
    )

    # =========================================================================
    # SLIDE 6: ANALIZA EFORT & SIMULATOR WHAT-IF
    # =========================================================================
    s6 = prs.slides.add_slide(blank)
    set_slide_bg(s6)
    add_header(s6, "Analiză Efort & Simulator „Ce-ar fi dacă?”", "Predicții fiziologice acționabile + explorare interactivă în timp real", 6)

    add_rect(s6, Inches(0.65), Inches(1.35), Inches(6.55), Inches(5.4), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_card_title(s6, Inches(0.95), Inches(1.6), Inches(5.95), "Ce estimează rețeaua neuronală pentru ciclist")
    add_bullets(
        s6, Inches(0.95), Inches(2.15), Inches(5.95), Inches(4.4),
        [
            ("6 intrări normalizate:", "Puls mediu, puls maxim, distanță (km), durată (min), viteză medie (km/h) și calorii arse."),
            ("4 ieșiri fiziologice:", "Scor Efort (0–100 + nivel), Risc Oboseală (%) & ore de recuperare, Cadență optimă (RPM) și Scor Pregătire (Readiness)."),
            ("Simulator What-If izolat:", "3 slidere interactive (Puls, Distanță, Durată) recalculează instant rețeaua fără a altera datele reale din tab-ul Ciclism."),
            ("Tranziție spre AI Coach:", "Buton direct «Întreabă Antrenorul AI despre acest efort» cu prompt pre-completat."),
            ("Transparență totală:", "Afișează sursa datelor (Health Connect vs. Simulare), numărul de ture antrenate, Val MSE și latența locală."),
        ],
        font_size=13.5, space_after=11
    )

    add_framed_screenshot(s6, "02_analiza_ml.png", Inches(7.5), Inches(1.25), Inches(5.15), Inches(5.55))
    set_notes(
        s6,
        "• Pe tura noastră Feleacu (24,6 km, 58 min, 143 bpm), modelul estimează instant 61/100 (Intens/Tempo), 47% oboseală, 25h recuperare și 88 RPM.\n"
        "• Sliderele «Ce-ar fi dacă?» sunt gândite pentru ca utilizatorul să vadă instant cum ar afecta un puls mai mare susținut, o distanță mai mare sau o durată mai lungă scorul de efort, oboseala și recuperarea — fără a modifica datele reale din Health Connect."
    )

    # =========================================================================
    # SLIDE 7: ANTRENOR AI (GOOGLE AI STUDIO / GEMINI)
    # =========================================================================
    s7 = prs.slides.add_slide(blank)
    set_slide_bg(s7)
    add_header(s7, "Antrenor AI — Google AI Studio (Gemini 2.5 Flash)", "Coaching conversațional ancorat în telemetria reală și ghidat de un fișier Markdown", 7)

    add_rect(s7, Inches(0.65), Inches(1.35), Inches(6.55), Inches(5.4), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_card_title(s7, Inches(0.95), Inches(1.6), Inches(5.95), "Personalitate controlată & integrare ușoară")
    add_bullets(
        s7, Inches(0.95), Inches(2.15), Inches(5.95), Inches(4.4),
        [
            ("Ghid editabil (ai_coach_persona.md):", "Definește tonul (onest, fără clișee), lungimea (90–160 cuvinte, text simplu), reguli de recuperare la oboseală ≥ 70% și limite medicale."),
            ("Context real automat:", "Ghidul de comportament, datele live din Health Connect și predicția ML sunt trimise automat către Gemini la fiecare întrebare."),
            ("Cheie API salvată local:", "Utilizatorul își lipește cheia gratuită din Google AI Studio direct în aplicație (stocată doar pe telefon) sau în local.properties."),
            ("Ușor de folosit și intuitiv:", "3 sugestii rapide de întrebări pentru ciclism, păstrarea mesajului scris la schimbarea tab-ului și reîncercare rapidă dacă lipsește conexiunea."),
        ],
        font_size=13.5, space_after=13
    )

    add_framed_screenshot(s7, "03_antrenor_ai.png", Inches(7.5), Inches(1.25), Inches(5.15), Inches(5.55))
    set_notes(
        s7,
        "• Antrenorul AI folosește Gemini 2.5 Flash prin REST, injectând automat telemetria reală și predicția ML.\n"
        "• Punctul forte: comportamentul AI-ului e definit într-un fișier editabil ai_coach_persona.md trimis în systemInstruction — răspunsuri scurte, pe cifrele tale, cu reguli clare de siguranță medicală."
    )

    # =========================================================================
    # SLIDE 8: DESIGN, ACCESIBILITATE & VERIFICARE
    # =========================================================================
    s8 = prs.slides.add_slide(blank)
    set_slide_bg(s8)
    add_header(s8, "Design, Accesibilitate & Verificare", "Calitate de producție verificată prin audit UX și 3 suite de teste unitare", 8)

    cards8 = [
        ("Design Curat & Intuitiv", TEAL, [
            ("Aspect curat și aerisit:", "Informațiile sunt grupate clar, cu separatoare discrete și fără elemente decorative care să distragă atenția."),
            ("Temă Light & Dark:", "Aplicația se adaptează automat la tema telefonului, păstrând contrast ridicat și cifre ușor de citit dintr-o privire."),
            ("Încărcare fluidă:", "Afișează contururi de previzualizare cât timp se citesc datele, în loc de un ecran gol cu un cerc care se învârte."),
        ]),
        ("Accesibilitate & Edge Cases", TEAL, [
            ("Scalare font mare:", "Stivuire automată verticală a metricilor la fontScale ≥ 1.35x pentru lizibilitate."),
            ("TalkBack complet:", "Semantica grupată pe carduri/rânduri și etichete pe sliderele ML."),
            ("Stări acționabile:", "Ecrane dedicate pentru Health Connect lipsă, permisiuni parțiale, date goale și erori de rețea."),
        ]),
        ("Testare & Build Curat", TEAL, [
            ("HealthModelsTest:", "Formatare ro_RO, agregare puls, durate și edge cases (0 / liste goale)."),
            ("CyclingEffortMlEngineTest:", "Verifică încărcarea JSON, limitele fiziologice și monotonicitatea efortului."),
            ("GeminiCoachPromptTest:", "Verifică persona, systemInstruction, alternanța user/model și 0 warning-uri Kotlin."),
        ]),
    ]
    for i, (title, color, items) in enumerate(cards8):
        cx = Inches(0.65 + i * 4.1)
        add_rect(s8, cx, Inches(1.45), Inches(3.8), Inches(5.2), fill_color=SURFACE, border_color=BORDER, radius=0.06)
        add_card_title(s8, cx + Inches(0.25), Inches(1.75), Inches(3.3), title, color=color, size=16)
        add_bullets(s8, cx + Inches(0.25), Inches(2.3), Inches(3.3), Inches(4.1), items, font_size=13, space_after=12)

    set_notes(
        s8,
        "• Interfața suportă nativ Light & Dark mode, scalare pentru font mare și TalkBack, iar în timpul încărcării afișează contururi de previzualizare fluide.\n"
        "• Două edge case-uri tratate concret: (1) permisiuni parțiale în Health Connect (dacă utilizatorul acordă doar pașii și refuză pulsul, aplicația nu dă crash și oferă un banner de completare); (2) lipsă date sau internet (ecran gol explicativ cu link spre Health Connect, respectiv mesaj clar în română + buton «Reîncearcă» în chat-ul AI).\n"
        "• Build curat: 0 erori, 0 warning-uri Kotlin și 3 suite de teste unitare verzi."
    )

    # =========================================================================
    # SLIDE 9: CONCLUZII & DIRECTII VIITOARE
    # =========================================================================
    s9 = prs.slides.add_slide(blank)
    set_slide_bg(s9)
    add_header(s9, "Concluzii & Direcții Viitoare", "O bază solidă, simplă și extensibilă pentru ciclism inteligent", 9)

    add_rect(s9, Inches(0.65), Inches(1.4), Inches(5.8), Inches(4.15), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_badge(s9, Inches(0.95), Inches(1.68), Inches(2.0), Inches(0.34), "CE AM REALIZAT", bg=TEAL_SOFT, fg=TEAL)
    add_bullets(
        s9, Inches(0.95), Inches(2.2), Inches(5.2), Inches(3.15),
        [
            ("Aplicație completă & curată:", "Structură self-explanatory, ușor de întreținut și demonstrat live pe emulator."),
            ("ML real 100% on-device:", "Antrenat pe 806.189 curse reale (Val MSE 0,000409), rulat local sub 1 ms."),
            ("AI personalizat & sigur:", "Gemini 2.5 Flash ghidat de ai_coach_persona.md pe datele reale din Health Connect."),
        ],
        font_size=14, space_after=12
    )

    add_rect(s9, Inches(6.85), Inches(1.4), Inches(5.8), Inches(4.15), fill_color=SURFACE, border_color=BORDER, radius=0.05)
    add_badge(s9, Inches(7.15), Inches(1.68), Inches(2.2), Inches(0.34), "DIRECȚII VIITOARE", bg=TEAL_SOFT, fg=TEAL)
    add_bullets(
        s9, Inches(7.15), Inches(2.2), Inches(5.2), Inches(3.15),
        [
            ("Senzori BLE live:", "Conectare directă la centuri de puls (0x180D) și senzori de cadență (0x1816)."),
            ("Trasee GPS & GPX:", "Înregistrare live în ForegroundService, profil de elevație și import/export GPX."),
            ("Calibrare personală ML:", "Adaptarea modelului pe istoricul pe 30–90 zile al fiecărui ciclist."),
        ],
        font_size=14, space_after=12
    )

    # Closing banner
    add_rect(s9, Inches(0.65), Inches(5.8), Inches(12.0), Inches(0.95), fill_color=TEAL, border_color=None, radius=0.12)
    ct = s9.shapes.add_textbox(Inches(0.95), Inches(5.96), Inches(11.4), Inches(0.65))
    ctf = ct.text_frame
    ctf.margin_left = ctf.margin_top = ctf.margin_right = ctf.margin_bottom = 0
    cp = ctf.paragraphs[0]
    cp.alignment = PP_ALIGN.CENTER
    cp.text = "Mulțumesc pentru atenție!   ·   Întrebări?   ·   github.com/MarcoMihalca/BetterCycle"
    cp.font.name = FONT_NAME
    cp.font.size = Pt(18)
    cp.font.bold = True
    cp.font.color.rgb = SURFACE

    set_notes(
        s9,
        "• Pe scurt: CycleHealth arată că putem combina date reale Health Connect, ML on-device antrenat pe un dataset mare și un antrenor AI controlat prin Markdown într-o aplicație simplă și rapidă.\n"
        "• Mulțumesc pentru atenție — pot face și un scurt demo live pe emulator dacă doriți!"
    )

    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    prs.save(OUT_PATH)
    print(f"Prezentare generata cu succes: {OUT_PATH} ({len(prs.slides)} slide-uri)")


if __name__ == "__main__":
    build_presentation()
