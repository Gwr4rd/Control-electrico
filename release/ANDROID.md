# Android: canales de distribución

Compila el módulo app con JDK 17, Android SDK 35 y Gradle 8.10.2. Los tipos release (GitHub) y huawei (tienda) producen APK **sin firmar**. Los tipos debug y pruebas no son para distribución. La publicación en AppGallery es para teléfonos compatibles con APK Android; no es un paquete HarmonyOS nativo.

1. Configura JAVA_HOME y ANDROID_HOME. Ejecuta `gradle testDebugUnitTest assembleHuawei assembleRelease bundleRelease`. Con un emulador de pruebas también ejecuta `gradle connectedDebugAndroidTest`.
2. En el equipo del titular, desde PowerShell, ejecuta `./release/Sign-Android.ps1` con Build Tools 36.0.0. La inicialización es de una sola vez para el titular original. No ejecutes -Initialize para actualizar ni crees otra clave.
3. Los binarios firmados se generan en la carpeta hermana ReleaseArtifacts. Verifica con apksigner verify --print-certs y compara las huellas con el certificado de producción. No distribuyas archivos de app/build directamente.
4. GitHub: utiliza únicamente el APK Android con linaje de firma v3 y, si corresponde, el AAB. Desde la versión 1.8.1 se rota la firma para API 28+ sin firmar con el certificado de depuración. Se debe conservar este linaje en futuras publicaciones. AppGallery: utiliza únicamente el APK Huawei. No envíes el almacén de claves.
5. El titular debe registrar en OAuth de Google el paquete com.gerar.controlelectrico y la huella SHA-1 de producción. No borres el cliente de la versión anterior. La disponibilidad de Google Play Services no garantiza que el proyecto OAuth acepte la nueva firma.
6. La sincronización de Supabase es opcional. Las copias a Huawei Drive requieren que esté disponible como proveedor del selector de Android o que se transfiera el archivo desde la aplicación del proveedor. No se configura acceso permanente a Huawei Drive.

## Actualizaciones en Android 10

Conserva ambos archivos de linaje. El APK de GitHub usa transition-v18.lineage: autoriza la compatibilidad de permisos de firma del certificado anterior para migrar el permiso interno de AndroidX. Sin esa capacidad, Android 10 rechaza la instalación con INSTALL_FAILED_DUPLICATE_PERMISSION. No habilita rollback. Protege también la clave anterior y no uses este linaje para proteger otros permisos de firma. El APK de Huawei no incorpora ese linaje.

## Custodia de la firma

La carpeta privada está bajo LocalAppData/ControlElectrico/Signing. No la subas al repositorio, no la adjuntes al release y no la compartas por chat. Guarda una copia segura y desconectada del archivo PKCS12 y del linaje. La contraseña generada está protegida por DPAPI de Windows para el perfil actual; copiar solo el archivo .dpapi no permite recuperarla en otro perfil. Antes de cambiar de equipo, resguarda por separado la contraseña en un gestor seguro y comprueba la restauración de la clave y las huellas.

SHA-256 de producción: bcd20328c3539186b9166ee163c082b357193a76e950f17f7f19b4c55e722ce3
SHA-1 para OAuth: 26:41:C1:7D:11:CB:2F:AE:8C:21:D1:AB:26:09:D0:81:4A:20:BC:26
