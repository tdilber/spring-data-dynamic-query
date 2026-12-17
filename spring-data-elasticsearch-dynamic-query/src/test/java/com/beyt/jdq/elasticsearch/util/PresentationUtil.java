package com.beyt.jdq.elasticsearch.util;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public class PresentationUtil {

    public static void prettyPrint(Object object) {
        try {
            var objectMapper = JsonMapper.builder().build();
            System.out.println("______________________________________________________________________________");
            System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(object));
            System.out.println("========================================================================");
        } catch (JacksonException e) {
            // ignore
        }
    }
}

