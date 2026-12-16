package utils;

import io.qameta.allure.Allure;
import io.qameta.allure.Attachment;

public class LogHelper {

    /**
     * Saves the logs for HTTP requests and responses to be displayed in the test report.
     *
     * @param log   The log content to be saved, typically containing request and response details
     *              such as headers, URI, body, and status code.
     *
     * @return      The same log content provided as input, allowing it to be attached to a report.
     */
    @Attachment(value = "Request and Response Logs", type = "text/plain")
    public static String saveLogs(String log) {
        return log;
    }

    /**
     * Saves the logs for HTTP requests and responses to be displayed in the test report.
     *
     * @param name  The name of the attachment, typically indicating the type of log (e.g., "Request", "Response").
     * @param log   The log content to be saved, typically containing request and response details
     *              such as headers, URI, body, and status code.
     */
    public static void saveCustomLogs(String name, String log) {
        Allure.addAttachment(name, "text/plain", log);
    }
}
