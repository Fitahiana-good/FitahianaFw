package Fitahianafw;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import Fitahianafw.model.ApiResponse;
import Fitahianafw.util.JsonSerializer;
class JsonSerializerTest {
    public static class Bean {
        public String getNom(){ return "Aina"; }
        public boolean isActif(){ return true; }
        public static String getStatic(){ return "not a property"; }
    }
    @Test void serializesScalarsEscapesAndNestedValues() {
        assertEquals("null",JsonSerializer.toJson(null));
        assertEquals("\"quote\\\"\\\\\\n\\t\\u0001\"",JsonSerializer.toJson("quote\"\\\n\t\u0001"));
        var data=new LinkedHashMap<String,Object>();data.put("nom","Élodie");data.put("values",List.of(1,true,new int[]{2,3}));
        assertEquals("{\"nom\":\"Élodie\",\"values\":[1,true,[2,3]]}",JsonSerializer.toJson(data));
        assertEquals("{\"nom\":\"Aina\",\"actif\":true}",JsonSerializer.toJson(new Bean()));
    }
    @Test void rejectsCyclesAndNonFiniteNumbersButAllowsRepeatedReferences() {
        var cycle=new ArrayList<Object>();cycle.add(cycle);
        assertThrows(IllegalArgumentException.class,()->JsonSerializer.toJson(cycle));
        assertThrows(IllegalArgumentException.class,()->JsonSerializer.toJson(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->JsonSerializer.toJson(Float.POSITIVE_INFINITY));
        var shared=List.of("ok");assertEquals("[[\"ok\"],[\"ok\"]]",JsonSerializer.toJson(List.of(shared,shared)));
    }
    @Test void apiResponseSeparatesPayloadAndHttpStatus() {
        var response=ApiResponse.status(201,Map.of("id",3));
        assertEquals(201,response.getStatus());assertEquals("{\"id\":3}",JsonSerializer.toJson(response.getData()));
        assertThrows(IllegalArgumentException.class,()->response.setStatus(999));
    }
}
