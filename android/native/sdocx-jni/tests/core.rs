//! Prova sul computer: `SDOCX_SAMPLE=/percorso/nota.sdocx cargo test`.
//! Senza la variabile il test viene saltato (nel repo non ci sono note di esempio).

#[test]
fn opens_and_exports_pdf() {
    let Ok(path) = std::env::var("SDOCX_SAMPLE") else {
        eprintln!("SDOCX_SAMPLE non impostata: test saltato");
        return;
    };
    let bytes = std::fs::read(&path).unwrap();
    let note = sdocx_jni::core::Note::open(&bytes).unwrap();
    assert!(note.page_count() >= 1);
    let pdf = note.render_pdf(&[]).unwrap();
    assert!(pdf.starts_with(b"%PDF"));
    let one = note.render_pdf(&[0]).unwrap();
    assert!(one.starts_with(b"%PDF"));
    let json = note.summary_json();
    assert!(json.starts_with("{\"pages\":"), "{json}");
    eprintln!("{json}");
}

#[test]
fn rejects_garbage() {
    assert!(sdocx_jni::core::Note::open(b"non una nota").is_err());
}
