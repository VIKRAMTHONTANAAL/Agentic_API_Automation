package client;

public class ClientFactory {

    private ClientFactory(){}

    /**
     * Creates and returns a new instance of ClientHelper, which implements the Client interface.
     *
     * @return a new Client instance (ClientHelper).
     */
    public static Client execution(){return new ClientHelper();}
}
