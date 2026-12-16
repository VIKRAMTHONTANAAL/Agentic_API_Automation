package deserializers;

import java.util.List;
import java.util.Map;

public class Config {

    private static Config instance;

    private Config(){}

    private Map<String, ConfigHelper> environments;

    public Map<String, ConfigHelper> getEnvironments(){return environments;}

    public void setEnvironments(Map<String, ConfigHelper> environment){this.environments = environment;}

    public static class ConfigHelper{

        private Map<String, String> host;

        private Map<String,ApiConfig> endpoints;

        private Map<String, String> secrets;

        public Map<String, String> getHost(){return host;}

        public void setHost(Map<String, String> host){this.host = host;}

        public Map<String,ApiConfig> getEndpoints(){return endpoints;}

        public void setEndpoints(Map<String,ApiConfig> endpoints){this.endpoints = endpoints;}

        public Map<String, String> getSecrets(){return secrets;}

        public void setSecrets(Map<String, String> secrets){this.secrets = secrets;}

        @Override
        public String toString(){
            return host+"\n"+endpoints;
        }
    }

    public static class ApiConfig{

        private String base_namespace;

        private List<Apis> apis;

        public String getBase_namespace(){return base_namespace;}

        public void setBase_namespace(String base_namespace){this.base_namespace = base_namespace;}

        public List<Apis> getApis(){return apis;}

        public void setApis(List<Apis> apis){this.apis = apis;}

        @Override
        public String toString(){
            return base_namespace+"\n"+apis;
        }
    }

    public static class Apis{

        private String methodName;

        private String url;

        private String methodType;

        public String getMethodName(){return methodName;}

        public void setMethodName(String methodName){this.methodName = methodName;}

        public String getUrl(){return url;}

        public void setUrl(String url){this.url = url;}

        public String getMethodType(){return methodType;}

        public void setMethodType(String methodType){this.methodType = methodType;}

        @Override
        public String toString(){
            return methodName+"\n"+url+"\n"+methodType;
        }
    }

    @Override
    public String toString(){
        return environments.toString();
    }
}

