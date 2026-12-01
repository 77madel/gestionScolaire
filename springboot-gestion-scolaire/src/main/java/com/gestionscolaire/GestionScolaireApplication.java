package com.gestionscolaire;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** @EnableScheduling active la génération automatique des bulletins en fin de période - cf. NOT-06. */
@SpringBootApplication
@EnableScheduling
public class GestionScolaireApplication {

    public static void main(String[] args) {
        SpringApplication.run(GestionScolaireApplication.class, args);
    }
}


