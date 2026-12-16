package deserializers;

/**
 * Process-wide settings loaded once in {@code hooks.Hooks#setup}: where the YAML config and the
 * JSON payload templates live. Per-scenario state does NOT belong here — use the thread-local
 * {@link utils.TestContext} so parallel scenarios never share data.
 */
public class Session {

    private static volatile Session instance;

    private String ymlFilePath;
    private String jsonFilePath;

    private Session() {
    }

    public static Session getInstance() {
        if (instance == null) {
            synchronized (Session.class) {
                if (instance == null) {
                    instance = new Session();
                }
            }
        }
        return instance;
    }

    public String getYmlFilePath() { return ymlFilePath; }

    public void setYmlFilePath(String ymlFilePath) { this.ymlFilePath = ymlFilePath; }

    public String getJsonFilePath() { return jsonFilePath; }

    public void setJsonFilePath(String jsonFilePath) { this.jsonFilePath = jsonFilePath; }
}
