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

## Repartidor 0.2.3 y Caja operativa 1.4.24

- Un folio aparece desde que Caja lo guarda con colonia y tarifa. Puede quedar en preparación o listo en cocina con dirección pendiente. Ambos casos siguen en preparación para reparto. Solo se cuenta como listo para recoger cuando Caja confirma cocina y domicilio.
- El detalle puede incluir el teléfono de entrega. La acción Llamar al cliente abre el marcador de Android sin permiso para llamar. No hay llamada automática. El contacto se muestra en pedidos operativos activos y confirmados. Se omite en los avisos y el historial de comisiones.
- Para actualizar por etapas, la ficha de entrega sigue siendo legible en 0.2.2. Caja añade al domicilio compartido una línea opcional «Teléfono de entrega · » y diez dígitos. La aplicación reconoce los avisos completos «Dirección pendiente · Espera a Caja» y «Listo en cocina · Dirección pendiente». Al entregar o anular, Caja limpia toda la ficha remota en la misma operación. El repartidor conserva acceso de lectura y Caja confirma la entrega.
- La compilación pública de CI prueba la demo. Para actualizar el equipo vinculado usa su misma firma (RIDER_DEBUG_STORE) y la configuración de cliente privada en app/src/main/assets/repartidor-config.json. No desinstales la app de operación ni sustituyas la firma para probar.

### Repartidor 0.2.4

En reparto real el contacto compartido aparece en la tarjeta y el detalle del folio activo. El marcador y el portapapeles son acciones manuales. La búsqueda en Google Maps usa calle, colonia y Mérida, Yucatán. Omite el teléfono y las referencias. Con domicilio pendiente sigue disponible la llamada si Caja envió el número.

El detalle permite seleccionar texto, hacer capturas y consultar la vista de aplicaciones recientes. La pantalla de acceso mantiene la protección. Las capturas y los datos copiados quedan fuera del control de la aplicación y pueden seguir en el teléfono tras entregar el pedido. Al volver a la bandeja se verifica el folio con Caja.

### Repartidor 0.2.5

La búsqueda en Maps usa la calle, el número exterior con su letra y la colonia. Los cruces y notas permanecen en el detalle y se conservan al copiar la dirección original. En domicilios sin número claro o con formatos ambiguos se permite ajustar la consulta antes de abrir Maps. Los ajustes del repartidor solo afectan a esa búsqueda.
