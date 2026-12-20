package client;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public interface Client {

    void createDynamicMethod(String host, String endpoint);

    void createDynamicMethod(String host, String endpoint, String[] params);

    Response executeApiMethod(String methodName, RequestSpecification reqSpec);
}
