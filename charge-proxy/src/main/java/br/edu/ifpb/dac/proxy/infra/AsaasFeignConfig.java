package br.edu.ifpb.dac.proxy.infra;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

public class AsaasFeignConfig {

    @Bean
    public RequestInterceptor asaasAuthInterceptor(@Value("${asaas.api-key}") String apiKey) {
        return template -> {
            template.header("access_token", apiKey);
            template.header("User-Agent", "dac-sistema-cobrancas");
            template.header("Accept", "application/json");
        };
    }
}
