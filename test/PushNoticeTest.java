package mx.pollofiestero.repartidor;
import java.util.Map;
public final class PushNoticeTest {
  public static void main(String[] args) {
    String uid="rider-prueba";
    var real=Map.of("riderUid",uid,"eventId","caja-operativa-00123456:listo","folio","0100","kind","listo");
    var pilot=Map.of("riderUid",uid,"eventId","caja-piloto-00123456:nuevo","folio","0100","kind","nuevo");
    if(PushNotice.fromData(real,uid,false)!=null||PushNotice.fromData(pilot,uid,true)!=null
        ||PushNotice.fromData(real,"otro",true)!=null
        ||!"Listo para recoger".equals(PushNotice.fromData(real,uid,true).title())
        ||!"Nuevo pedido".equals(PushNotice.fromData(pilot,uid,false).title()))
      throw new AssertionError("Los avisos deben respetar canal y destinatario");
  }
}
