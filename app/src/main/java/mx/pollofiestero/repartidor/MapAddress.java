package mx.pollofiestero.repartidor;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Consulta de Maps independiente de la dirección literal de la comanda. */
final class MapAddress {
    private MapAddress() {}
    // X separa cruces. Una letra que pertenece al nombre de una palabra no es un sufijo.
    private static final String ROAD = "(\\d{1,4}(?:(?:\\s*-\\s*|\\s*)[A-WYZ](?![A-Z0-9]))?(?:\\s+BIS\\b)?)";
    private static final Pattern PREFIX = Pattern.compile("^(?:(CALLE|C|AVENIDA|AV)\\.?\\s*)?"+ROAD+"(?=$|[\\s,.#º]|X\\s*\\d|N[ÚUO°])");
    private static final Pattern MARK = Pattern.compile("(?:#|\\bN(?:[ÚU]M(?:ERO)?|RO|O|[º°])?\\.?)[ :]*(?=\\d)");
    private static final Pattern HOUSE = Pattern.compile("^(\\d{1,5}(?:(?:\\s*-\\s*|\\s*)[A-WYZ](?![A-Z0-9])|X(?![A-Z0-9]))?(?:\\s+BIS\\b)?)(?=$|[\\s,.;#()]|X\\s*\\d)");
    private static final Pattern CROSSING = Pattern.compile("^(?:X|POR|ENTRE|ESQ(?:UINA)?\\.?|CRUCES?)\\s*(?:CALLES?\\s*)?\\d.*");
    private static final Pattern SECOND_CROSS = Pattern.compile("^\\d{1,4}[A-Z]?[, ]+(?:Y|E|&)\\s*\\d.*");

    private static String number(String s) {
        return s.replaceAll("[\\s-]","").replaceFirst("BIS$", " Bis");
    }
    static String shortForm(String street, String area) {
        String text=street.trim().replaceAll("[\\s\\u00a0]+"," ").toUpperCase(Locale.ROOT);
        Matcher road=PREFIX.matcher(text);
        if(!road.find())return "";
        boolean avenue=road.group(1)!=null && road.group(1).startsWith("AV");
        String tail=text.substring(road.end()).replaceFirst("^[ ,.]+","");
        Matcher marker=MARK.matcher(tail);
        boolean marked=marker.find();
        if(marked) {
            String prefix=tail.substring(0,marker.start()).trim();
            // Solo admitir cruces numéricos antes del número exterior.
            if(!prefix.isEmpty()&&!CROSSING.matcher(prefix).matches())return "";
            tail=tail.substring(marker.end());
            if(marker.find())return "";
        }
        Matcher house=HOUSE.matcher(tail);
        if(!house.find())return "";
        if(!marked && SECOND_CROSS.matcher(tail).matches())return "";
        String zone=area.trim().replaceAll("[\\s\\u00a0]+"," ");
        if(zone.isEmpty())return "";
        return (avenue?"Avenida ":"Calle ")+number(road.group(2))+" "+number(house.group(1))+", "+zone;
    }
}
