package utils;
import deserializers.Config;
import deserializers.Session;
import org.yaml.snakeyaml.Yaml;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
public class ymlReader {
    private static String dataPath = Session.getInstance().getYmlFilePath();
    /**
     * Reads and parses the YAML configuration file, deserializing it into a Config object.
     *
     * @return Config object with the deserialized content of the YAML file.
     */
    public static Config getConfig() {
        Config config_1;
        try {
            String yamlContent = new String(Files.readAllBytes(Paths.get(dataPath)));
            Yaml yaml = new Yaml();
            config_1 = yaml.loadAs(yamlContent, Config.class);
        } catch (FileNotFoundException e) {
            throw new RuntimeException("YAML config not found at path: " + dataPath);
        } catch (IOException e) {
            throw new RuntimeException("IOException while reading YAML config: " + dataPath);
        }
        return config_1;
    }
}