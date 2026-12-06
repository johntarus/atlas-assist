package com.dlight.atlasassist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

@SpringBootApplication
@ConfigurationPropertiesScan
// Serialize Page results as a stable { content, page } JSON shape instead of the raw PageImpl.
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
public class AtlasAssistApplication {

    public static void main(String[] args) {
        SpringApplication.run(AtlasAssistApplication.class, args);
    }

}
