package mx.pollofiestero.repartidor;
import java.time.Instant;
import java.util.Map;
import java.util.List;
public class DeliveredTodayTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        long time=Instant.parse("2026-12-10T05:55:00Z").toEpochMilli();
        long next=Instant.parse("2026-12-10T06:00:00Z").toEpochMilli();
        check(DeliveredToday.day(time).equals("2026-12-09"));
        check(DeliveredToday.day(next).equals("2026-12-10"));
        var a=DeliveredToday.parse(Map.of("folio","0043","entregadoMs",time,"dia","2026-12-09","comisionCentavos",2000L,"porCobrarCentavos",20500L),"2026-12-09");
        check(a!=null&&a.hour().equals("23:55")&&a.fee()==2000&&a.due()==20500);
        check(DeliveredToday.parse(Map.of("folio","0043","entregadoMs",time,"dia","2026-12-10","comisionCentavos",2000L,"porCobrarCentavos",20500L),"2026-12-10")==null);
        var b=new DeliveredToday("0044",time+1,2535,0);
        var rows=List.of(a,b).stream().sorted(DeliveredToday.RECENT).toList();
        check(rows.get(0).equals(b));
        check(DeliveredToday.money(rows.stream().mapToLong(DeliveredToday::fee).sum()).equals("$45.35"));
        System.out.println("Hoy: fecha de Mérida, turno, comisiones y saldo por cobrar verificados.");
    }
}
