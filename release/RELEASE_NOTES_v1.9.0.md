# Control Eléctrico 1.9.0 para Android

Android 10 o posterior · código de versión 18 · paquete `com.gerar.controlelectrico`.

- La edición de GitHub conserva el aviso de actualización y comprueba la identidad y la versión del APK antes de abrir el instalador. La edición de AppGallery no contiene ese instalador y recibe actualizaciones desde la tienda.
- Las instalaciones nuevas empiezan sin usuarios de ejemplo. Las instalaciones existentes conservan sus registros al actualizar.
- Recibos, lecturas, servicios, pagos, informes y respaldos locales no requieren cuenta de Google. Google Sheets es opcional. Hasta registrar la nueva firma en Google OAuth, el inicio de sesión de Sheets puede fallar; puedes usar un respaldo JSON o CSV. El selector de archivos permite elegir proveedores compatibles.
- La política de privacidad está disponible sin conexión en el menú Privacidad.

## Actualizar desde GitHub

Exporta un respaldo JSON a una ubicación externa antes de actualizar. Instala **ControlElectrico-Android-1.9.0.apk** sobre el APK oficial 1.8.1 sin desinstalarlo. Esta edición incluye una prueba de rotación de firma. Si Android rechaza el paquete, conserva tu instalación y comprueba el origen del APK anterior. No uses el AAB como instalador.

## Verificar la descarga

- SHA-256 del APK Android: `c5731fcb8b5980de696eb9f724c1b5f3bd26c506d0dd436d82a4330ca7bfd721`.
- SHA-256 del certificado de producción: `bcd20328c3539186b9166ee163c082b357193a76e950f17f7f19b4c55e722ce3`.
- [Política de privacidad](https://github.com/Gwr4rd/Control-electrico/blob/main/app/src/main/res/raw/privacy_es.txt)

## Distribución

El archivo `ControlElectrico-Huawei-1.9.0.apk` está destinado a AppGallery. Para pasar desde la versión 1.8.1 de GitHub a la tienda, actualiza primero mediante el APK de transición de GitHub y guarda un respaldo. La tienda debe ofrecer una versión posterior compatible.
