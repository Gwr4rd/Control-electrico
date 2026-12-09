# Control Eléctrico 1.7.7 — Pruebas 1

APK para Android 10 o posterior. Se instala como **Control Electrico Pruebas**, separado de la aplicación habitual. No actualiza ni reemplaza la instalación existente: no está disponible aquí su clave original de firma. No desinstales la app habitual.

## Cambios Android

- Evita cobrar una décima adicional por errores de coma flotante.
- Restaura la configuración de facturación al reemplazar datos desde JSON/CSV; al fusionar conserva la configuración actual.
- Lee los respaldos protegidos anteriores de Android y los de la web. Los nuevos exportan explícitamente los parámetros de cifrado; las versiones Android antiguas no podrán abrirlos hasta actualizarse.
- Conserva las ediciones locales nuevas al resolver conflictos de sincronización.

## Cómo probar

1. Exporta un respaldo JSON desde tu aplicación habitual y consérvalo.
2. Descarga e instala `ControlElectrico-Android-1.7.7-pruebas.1.apk`.
3. Abre **Control Electrico Pruebas**, importa una copia del JSON y comprueba usuarios, recibos, lecturas, pagos y totales.
4. Para esta primera comprobación usa los datos locales y deja Supabase sin configurar. La app habitual conserva sus propios datos.

Compilación comprobada y pruebas unitarias ejecutadas sobre la variante `pruebas`. No se ha probado en un teléfono físico. Esta versión preliminar usa un certificado de prueba diferente al de v1.7.6 y no sustituye la última versión estable de GitHub.

Para reproducir: JDK 17, SDK 35, Gradle 8.10.2; `gradle testPruebasUnitTest assemblePruebas`. El APK generado está en `app/build/outputs/apk/pruebas/`.
