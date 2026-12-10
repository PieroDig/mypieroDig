//! Parte del ponte indipendente da JNI, così si può provare sul computer con `cargo test`.

use sdocx::{Document, LayoutDocument, RenderOptions};

pub struct Note {
    doc: Document,
    layout: LayoutDocument,
    fonts: sdocx::fonts::FontBook,
    /// Indici delle pagine visibili, senza le pagine vuote che Samsung Notes lascia in coda.
    pages: Vec<usize>,
    warnings: usize,
}

impl Note {
    pub fn open(bytes: &[u8]) -> Result<Self, String> {
        let parsed = sdocx::parse_bytes_detailed(bytes).map_err(|e| e.to_string())?;
        let warnings = parsed.report.diagnostics.len();
        let doc = parsed.into_document();
        let layout = sdocx::layout_document(&doc);
        let pages = trim_blank(&layout);
        Ok(Self { doc, layout, fonts: sdocx::fonts::FontBook::default(), pages, warnings })
    }

    pub fn page_count(&self) -> usize {
        self.pages.len()
    }

    /// PDF delle pagine scelte (indici tra quelle visibili); vuoto = tutte.
    pub fn render_pdf(&self, wanted: &[usize]) -> Result<Vec<u8>, String> {
        let pages: Vec<usize> = if wanted.is_empty() {
            self.pages.clone()
        } else {
            wanted.iter().filter_map(|&i| self.pages.get(i).copied()).collect()
        };
        if pages.is_empty() {
            return Err("la nota non ha pagine da esportare".into());
        }
        let options = sdocx::PdfOptions::from_font_book(&self.fonts);
        let out = sdocx::render_layout_pages_pdf_detailed_with_fonts(
            &self.doc,
            &self.layout,
            &pages,
            &RenderOptions::default(),
            &options,
            &self.fonts,
        )
        .map_err(|e| e.to_string())?;
        Ok(out.bytes)
    }

    /// Riepilogo come quello della scheda «Riepilogo» della versione web.
    pub fn summary_json(&self) -> String {
        let mut strokes = 0usize;
        let mut objects = 0usize;
        let mut paper = 0usize;
        let mut sizes = String::new();
        for (n, &i) in self.pages.iter().enumerate() {
            let page = &self.layout.pages[i].page;
            strokes += page.strokes().count();
            objects += page.objects.len();
            if page.background.pdf_paper.as_ref().is_some_and(|p| !p.is_empty()) {
                paper += 1;
            }
            if n > 0 {
                sizes.push(',');
            }
            sizes.push_str(&format!("[{},{}]", num(page.width as f64), num(page.height as f64)));
        }
        format!(
            "{{\"pages\":{},\"objects\":{},\"strokes\":{},\"others\":{},\"pdfPaper\":{},\"warnings\":{},\"sizes\":[{}]}}",
            self.pages.len(),
            objects,
            strokes,
            objects.saturating_sub(strokes),
            paper,
            self.warnings,
            sizes
        )
    }
}

fn num(v: f64) -> String {
    if v.is_finite() { format!("{v}") } else { "0".into() }
}

/// Samsung Notes salva spesso una pagina vuota in coda: non va mostrata né esportata.
fn trim_blank(layout: &LayoutDocument) -> Vec<usize> {
    let mut n = layout.pages.len();
    while n > 1 {
        let page = &layout.pages[n - 1].page;
        let has_paper = page.background.pdf_paper.as_ref().is_some_and(|p| !p.is_empty());
        if has_paper || page.strokes().next().is_some() || !page_is_blank(page) {
            break;
        }
        n -= 1;
    }
    (0..n).collect()
}

fn page_is_blank(page: &sdocx::Page) -> bool {
    use sdocx::{PageElement, PageObjectContent};
    page.objects.iter().all(|o| match &o.content {
        PageObjectContent::Element(PageElement::TextBox(t)) => {
            t.text.trim().is_empty() && t.object_spans.is_empty()
        }
        _ => false,
    })
}
