# I metodi nativi sono chiamati dal motore Rust tramite JNI: non vanno rinominati.
-keepclasseswithmembernames class dev.pierodig.sdocx.engine.SdocxNative { native <methods>; }
