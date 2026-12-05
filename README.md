# Repartidor Pollo Fiestero

App Android compañera para consultar pedidos a domicilio sin interrumpir caja. La POS sigue siendo la fuente de los pedidos y de su estado.

## Probar
Instala el APK y toca **Probar con pedidos ficticios**. No requiere cuenta, conexión ni acceso a los datos de caja. La bandeja separa **Listos** de **En preparación**; el folio muestra colonia, domicilio, referencias y cobro pendiente. La demo no modifica pedidos.

## Conectar la bandeja a Firebase
1. Crea un proyecto **de pruebas** en tu cuenta de Google y registra una app Android con `mx.pollofiestero.repartidor`. Coloca su archivo `google-services.json` en `app/` (no lo subas al repositorio).
2. Activa Authentication con correo y contraseña. Crea una cuenta para el repartidor. Crea una base de Firestore y despliega `firestore.rules`; mientras no haya reglas, no uses datos reales.
3. Para probar sin la POS, desde la consola de Firebase crea un documento en `reparto/{idEstable}` con los campos del contrato siguiente. `riderUid` es el UID de Authentication, no el correo. Usa un domicilio ficticio.
4. Compila con JDK 17, Android SDK 36 y Gradle 8.11.1: `gradle :app:assembleDebug`. Instala la variante configurada e inicia sesión en la app. Prueba que un cambio de `preparando` a `listo` aparezca en el celular con datos móviles.

### Contrato con la POS
`reparto/{idEstable}`: un documento por pedido (ID único estable, no el folio impreso).
- `riderUid`: UID del repartidor asignado.
- `folio`, `colonia`, `direccion`, `referencias`: texto. No incluir datos que no necesita reparto.
- `estado`: `preparando`, `listo`, `entregado` o `anulado`.
- `creadoMs`: hora original en milisegundos Unix. `cobrarCentavos`: entero no negativo, o campo omitido si no se confirma cuánto cobrar.

El repartidor solo lee documentos activos propios; la app no cambia estados. Las escrituras de producción deben salir de un publicador autorizado de POS con verificación del rol y reintento sin duplicar folios, nunca con una clave de administración en el APK. Esta versión no instala ese publicador en la POS ni activa notificaciones push. En la primera prueba usa pedidos ficticios; la opción de cobrar no modifica caja.
