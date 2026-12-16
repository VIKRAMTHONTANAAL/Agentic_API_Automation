package utils;

import deserializers.Session;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.Map;

public class JsonReader {

    private static String dataPath = Session.getInstance().getJsonFilePath();

    /**
     * Reads a JSON file and retrieves the value associated with the specified JSON key.
     * If parameters are provided, placeholders in the format {{key}} will be replaced with the corresponding values.
     *
     * @param jsonFileName The name of the JSON file to read.
     * @param jsonKey      The key in the JSON file whose value needs to be retrieved.
     * @param parameters   A map of parameters to replace placeholders within the JSON value (optional).
     *
     * @return The value associated with the specified JSON key as a String, with placeholders replaced if provided.
     *
     * @throws RuntimeException if the JSON file is not found, cannot be read, or does not contain the specified key.
     */
    public static String extractJsonData(String jsonFileName, String jsonKey, Map<String, Object> parameters) {
        JSONParser parser = new JSONParser();
        Object body;
        try {
            body = ((JSONObject)parser.parse(new FileReader(dataPath+jsonFileName))).get(jsonKey);

            if (body == null) {
                throw new RuntimeException("NO DATA FOUND in JSON file '" + jsonFileName +"' for key '"+jsonKey+"'");
            }

            if(parameters!=null){
                for (Map.Entry<String, Object> entry : parameters.entrySet()) {
                    String placeholder;
                    if (entry.getValue() instanceof Boolean || entry.getValue() instanceof Integer) {
                        placeholder = "\"{{" + entry.getKey() + "}}\"";
                    } else {
                        placeholder = "{{" + entry.getKey() + "}}";
                    }
                    body = body.toString().replace(placeholder, entry.getValue().toString());
                }
            }
        } catch (FileNotFoundException e) {
            throw new RuntimeException("JSON file not found at path: " + dataPath+jsonFileName);
        } catch (IOException e) {
            throw new RuntimeException("IOException while reading file: " + jsonFileName);
        } catch (ParseException e) {
            throw new RuntimeException("Parse Exception occured while Parsing: " + jsonFileName);
        }

        return body.toString();
    }

    /**
     * Overloaded method to read a JSON file and retrieve the value associated with the specified JSON key.
     * This version does not include placeholder replacements.
     *
     * @param jsonFileName The name of the JSON file to read.
     * @param jsonKey      The key in the JSON file whose value needs to be retrieved.
     *
     * @return The value associated with the specified JSON key as a String.
     *
     * @throws RuntimeException if the JSON file is not found, cannot be read, or does not contain the specified key.
     */
    public static String extractJsonData(String jsonFileName, String jsonKey) {
        return extractJsonData(jsonFileName,jsonKey,null);
    }
}
