package com.suxberger.erp.servidor;

import org.springframework.boot.SpringApplication;

public class TestServidorApplication {

    public static void main(String[] args) {
        SpringApplication.from(ServidorApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
