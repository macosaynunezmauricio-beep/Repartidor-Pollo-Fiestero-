package mx.pollofiestero.repartidor;
import java.util.List;
import java.util.Map;
public class DeliveryTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        var list = Delivery.demo(System.currentTimeMillis()).stream().sorted(Delivery.ORDER).toList();
        check(list.stream().map(Delivery::folio).toList().equals(List.of("0007","0008","0009")));
        check(list.get(0).payment().contains("205") && list.get(1).payment().contains("No cobrar"));
        check(list.get(2).payment().contains("confirmar"));
        check(Delivery.parse("id", Map.of("estado","anulado","folio","0001")) == null);
        check(Delivery.parse("id", Map.of("estado","entregado","folio","0001")) == null);
        check(Delivery.parse("id", Map.of("estado","listo","folio","   ")) == null);
        check(Delivery.parse("id", Map.of("estado","listo","folio","0010","cobrarCentavos",-1L)).cents() == null);
        check(Delivery.parse("id", Map.of("estado","listo","folio","0010","cobrarCentavos",1000.7)).cents() == null);
        System.out.println("Bandeja, estados y montos: OK");
    }
}
