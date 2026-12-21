package com.example.militaryassetmanagementsystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MilitaryAssetManagementSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(MilitaryAssetManagementSystemApplication.class, args);
    }

}
