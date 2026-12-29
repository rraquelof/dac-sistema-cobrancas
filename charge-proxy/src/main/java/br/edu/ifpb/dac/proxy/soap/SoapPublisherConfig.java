package br.edu.ifpb.dac.proxy.soap;

import jakarta.xml.ws.Endpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SoapPublisherConfig {

    private static final Logger log = LoggerFactory.getLogger(SoapPublisherConfig.class);

    @Bean(destroyMethod = "stop")
    public Endpoint chargeProxySoapEndpoint(
            ChargeProxySoapServiceImpl service,
            @Value("${soap.port:8082}") int soapPort,
            @Value("${soap.path:/ws/charge-proxy}") String soapPath
    ) {
        String address = "http://0.0.0.0:" + soapPort + soapPath;
        Endpoint endpoint = Endpoint.publish(address, service);
        log.info("SOAP/WSDL publicado em {}?wsdl", address);
        return endpoint;
    }
}
