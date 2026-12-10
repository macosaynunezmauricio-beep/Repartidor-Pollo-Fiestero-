package mx.pollofiestero.repartidor;
import java.util.Map;
public class PushNoticeTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Map<String,String> data=Map.of("eventId","caja-piloto-12345678:listo","riderUid","uno",
            "kind","listo","folio","0045","address","Domicilio sensible","amount","205");
        var notice=PushNotice.fromData(data,"uno");
        check(notice!=null&&notice.title().equals("Listo para recoger")&&notice.text().equals("Folio 0045 · Abre Repartidor."));
        check(PushNotice.fromData(data,"otro")==null);
        check(PushNotice.fromData(data,null)==null);
        check(PushNotice.fromData(Map.of("eventId","bad","kind","nuevo","folio","0045","riderUid","uno"),"uno")==null);
        check(PushNotice.fromData(Map.of("eventId","caja-piloto-12345678:nuevo","kind","listo","folio","0045","riderUid","uno"),"uno")==null);
        System.out.println("Avisos: destino autenticado, contenido fijo y sin datos privados.");
    }
}
