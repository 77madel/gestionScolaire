package com.gestionscolaire.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class AppConfig {

    @Bean
    public RestTemplate restTemplate() {
        // Sans délai, un fournisseur qui ne répond pas bloquerait les envois.
        SimpleClientHttpRequestFactory requetes = new SimpleClientHttpRequestFactory();
        requetes.setConnectTimeout(10_000);
        requetes.setReadTimeout(20_000);
        return new RestTemplate(requetes);
    }
}
