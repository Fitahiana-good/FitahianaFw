package sante.helper;

import Fitahianafw.model.JsonResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class Json {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private Json() {}

  public static JsonResponse response(int status, Object value) {
    try {
      return new JsonResponse(status, MAPPER.writeValueAsString(value));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Sérialisation JSON impossible", e);
    }
  }

  public static JsonResponse error(int status, String message) {
    return response(status, java.util.Map.of("error", message));
  }
}
