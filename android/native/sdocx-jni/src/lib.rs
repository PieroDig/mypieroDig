//! Ponte JNI tra l'app Android e il motore `sdocx` (twangodev/sdocx, GPL-3.0).
//!
//! Il lato Kotlin apre una nota con `nativeOpen`, che restituisce un handle opaco,
//! poi chiede il PDF delle pagine (`nativeRenderPdf`) e un riepilogo in JSON
//! (`nativeSummary`). L'anteprima sull'app usa il PDF prodotto qui, così ciò che
//! si vede è esattamente ciò che si esporta.

use std::panic::{AssertUnwindSafe, catch_unwind};

pub mod core;

use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JIntArray};
use jni::sys::{jbyteArray, jlong, jstring};

fn throw(env: &mut JNIEnv, msg: &str) {
    let _ = env.throw_new("java/io/IOException", msg);
}

fn guarded<T>(env: &mut JNIEnv, fallback: T, f: impl FnOnce(&mut JNIEnv) -> Result<T, String>) -> T {
    match catch_unwind(AssertUnwindSafe(|| f(env))) {
        Ok(Ok(v)) => v,
        Ok(Err(msg)) => {
            throw(env, &msg);
            fallback
        }
        Err(_) => {
            throw(env, "errore interno del motore di decodifica");
            fallback
        }
    }
}

unsafe fn note<'a>(handle: jlong) -> Result<&'a core::Note, String> {
    if handle == 0 {
        return Err("nota già chiusa".into());
    }
    Ok(unsafe { &*(handle as *const core::Note) })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_pierodig_sdocx_engine_SdocxNative_nativeOpen(
    mut env: JNIEnv,
    _class: JClass,
    bytes: JByteArray,
) -> jlong {
    guarded(&mut env, 0, |env| {
        let data = env.convert_byte_array(&bytes).map_err(|e| e.to_string())?;
        let note = core::Note::open(&data)?;
        Ok(Box::into_raw(Box::new(note)) as jlong)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_pierodig_sdocx_engine_SdocxNative_nativeClose(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        drop(unsafe { Box::from_raw(handle as *mut core::Note) });
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_pierodig_sdocx_engine_SdocxNative_nativeSummary(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    guarded(&mut env, std::ptr::null_mut(), |env| {
        let json = unsafe { note(handle) }?.summary_json();
        env.new_string(json).map(|s| s.into_raw()).map_err(|e| e.to_string())
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_pierodig_sdocx_engine_SdocxNative_nativeRenderPdf(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    pages: JIntArray,
) -> jbyteArray {
    guarded(&mut env, std::ptr::null_mut(), |env| {
        let n = env.get_array_length(&pages).map_err(|e| e.to_string())? as usize;
        let mut buf = vec![0i32; n];
        env.get_int_array_region(&pages, 0, &mut buf).map_err(|e| e.to_string())?;
        let idx: Vec<usize> = buf.into_iter().filter(|&i| i >= 0).map(|i| i as usize).collect();
        let pdf = unsafe { note(handle) }?.render_pdf(&idx)?;
        env.byte_array_from_slice(&pdf).map(|a| a.into_raw()).map_err(|e| e.to_string())
    })
}
