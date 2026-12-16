package mx.pollofiestero.repartidor;

import java.util.Map;

record PushNotice(String id, String title, String text) {
    static final String TEST_TITLE="Aviso de prueba";
    static PushNotice fromData(Map<String,String> data,String signedInUid) {
        return fromData(data,signedInUid,false);
    }
    static PushNotice fromData(Map<String,String> data,String signedInUid,boolean operativo) {
        String id=data.get("eventId"), kind=data.get("kind"), folio=data.get("folio");
        if(signedInUid==null||!signedInUid.equals(data.get("riderUid"))||id==null||
            !id.matches((operativo?"caja-operativa-":"caja-piloto-")+"[a-zA-Z0-9-]{8,80}:(nuevo|listo)")||folio==null||
            !folio.matches("[0-9]{4,10}")||kind==null||!id.endsWith(":"+kind))return null;
        return switch(kind){
            case "nuevo" -> new PushNotice(id,"Nuevo pedido","Folio "+folio+" · Abre Repartidor.");
            case "listo" -> new PushNotice(id,"Listo para recoger","Folio "+folio+" · Abre Repartidor.");
            default -> null;
        };
    }
}
