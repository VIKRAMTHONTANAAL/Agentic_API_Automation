package hooks;

import client.Client;
import client.ClientFactory;
import deserializers.Session;
import io.cucumber.java.BeforeAll;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class Hooks {

    /**
     * Setup method to read the file property and store jsonFilePath and ymlFilePath.
     * This runs before all test scenarios.
     */
    @BeforeAll
    public static void setup() {
        Properties properties = new Properties();
        try {
            InputStream inputStream = new FileInputStream("filePath.properties");
            properties.load(inputStream);
            Session.getInstance().setJsonFilePath(properties.getProperty("jsonFilePath"));
            Session.getInstance().setYmlFilePath(properties.getProperty("ymlFilePath"));
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
