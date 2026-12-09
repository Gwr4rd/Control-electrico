# Control Eléctrico 1.8.0 · Android

## Cierre y conciliación
En Resumen, elige un periodo y «Todos los usuarios». Conciliación compara el recibo y los servicios del mes con las cuotas distribuidas. La diferencia es positiva si falta repartir y negativa si se asignó de más. Los redondeos eléctricos se muestran por separado; abonos y deudas anteriores no forman parte del recibo mensual.

«Cerrar periodo» protege las operaciones del mes. Si hay una diferencia, explica por qué la aceptas. «Reabrir periodo» siempre exige un motivo. Un cambio en otro periodo, en la configuración o en un usuario también se rechaza si altera los resultados o las deudas de un mes cerrado. No hay que desinstalar la versión anterior para actualizar.

## Historial
Desde el periodo o desde menú → Diagnóstico → Historial de cambios puedes consultar las altas, correcciones y anulaciones desde esta versión. Se muestran el origen (Android local, importación o Supabase), la fecha y los valores anteriores y posteriores. El historial no identifica a una persona autenticada ni reconstruye cambios previos a la actualización.

El cierre y el historial residen en Room **en este dispositivo**. Los formatos existentes de intercambio (CSV, JSON, Sheets y Supabase) continúan transportando los datos operativos, no el registro de auditoría ni los cierres. Un cambio entrante que afecte a un mes cerrado localmente se rechaza sin reemplazar sus datos.

## Lectura del PDF
Al importar se muestra la primera página y se señalan los valores que faltan o que no se confirmaron por su posición. El formulario no reutiliza cargos del PDF anterior. Puedes abrir el original y comprobar el total reconstruido contra TOTAL DEL MES. Un descuento, un cargo no reconocido o una tarifa estimada pueden impedir la coincidencia: el usuario debe revisar estos casos antes de guardar.

## Verificación técnica
- Android 10 o superior. Room v3 conserva las migraciones desde v1 y v2, sin recreación destructiva.
- Pruebas: `testDebugUnitTest`, `connectedDebugAndroidTest` y `assembleRelease`.
- Las bases de prueba contienen solo datos ficticios. La estructura de v2 proviene de una copia SQLite abierta por el APK 1.7.6 en el emulador. La de v1 reproduce el estado anterior a la tabla de pagos.
- La apertura, las escrituras contables y la auditoría se ejecutan fuera del hilo de interfaz; cada modificación se registra en la misma transacción que los datos que cambia.
