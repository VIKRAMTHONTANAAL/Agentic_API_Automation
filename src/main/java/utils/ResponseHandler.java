package utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.response.Response;

public class ResponseHandler {

    /**
     * Deserializes a JSON response into an instance of the specified class type.
     *
     * @param <T>       The type of the class into which the response will be deserialized.
     * @param response  The HTTP response to be deserialized.
     * @param T         The class type into which the response will be deserialized.
     * @return          An instance of the specified class containing the deserialized data from the response.
     */
    public static <T> T  deserializedResponse(Response response, Class T ){
        ObjectMapper mapper = new ObjectMapper();
        T responseDeserialized = null;
        try {
            responseDeserialized = (T) mapper.readValue(response.asString(), T);
            String jsonStr = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(responseDeserialized); // Pretty print JSON
            System.out.println("Handling Response: \n"+responseDeserialized);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            e.printStackTrace(System.out);
        }
        return responseDeserialized;
    }
}
