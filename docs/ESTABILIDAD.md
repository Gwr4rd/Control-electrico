# Verificación de datos y sincronización

Esta revisión corrige el cobro de una décima adicional por errores de coma flotante,
el IGV cero en web/Windows, la pérdida de configuración al restaurar respaldos
Android y de configuración/historial al importar CSV web/Windows.

Los respaldos cifrados nuevos usan el mismo formato AES-GCM/PBKDF2-SHA256 en
Android, web y Windows. Se siguen leyendo los respaldos Android anteriores
(120 000 iteraciones) y los web (180 000). Para leer respaldos nuevos desde otro
dispositivo, actualiza también esa aplicación; las versiones Android anteriores
no reconocen el parámetro de iteraciones.

Al resolver conflictos de sincronización se usa la copia local actual. Si hay
nuevas ediciones durante la subida, se conservan y se requiere volver a comparar
las copias. No se marca la copia local como sincronizada ni se reemplaza con una
captura anterior. Las revisiones del servidor siguen evitando escrituras obsoletas.

## Comprobaciones

- `cd web && pnpm install --frozen-lockfile && pnpm test && pnpm build`
- Android con JDK 17, SDK 35 y Gradle 8.10.2: `gradle testDebugUnitTest assembleDebug`
- Renderer Windows: `cd windows && pnpm test && pnpm build:web`

Las pruebas incluyen deudas y pagos, redondeos, servicios, JSON/CSV,
compatibilidad de cifrado, contraseña incorrecta y conflictos/errores de red.
Los fixtures cifrados usan exclusivamente datos ficticios y la contraseña de
prueba `prueba-123`. Las pruebas de sincronización usan un servidor simulado.
GitHub Actions ejecuta los tests y builds Android/web en cada cambio.

Pendiente: sincronización con dos dispositivos y un Supabase real, prueba de
actualización en teléfono con la misma firma de la instalación existente,
permisos/documentos/OCR y empaquetado MSI. Exporta un respaldo JSON antes de
probar una actualización; no desinstales la aplicación para resolver una firma
diferente. No se cambió la clave de firma de producción ni se publicó un release.
