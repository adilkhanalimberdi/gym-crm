package com.epam.gymcrm.web.logging;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SensitiveDataMaskerTest {

    @Test
    void maskJson_hidesEveryPasswordAndTokenField() {
        String json = "{\"username\":\"John\",\"oldPassword\":\"a\\\"b\",\"newPassword\":\"new\","
                + "\"password\" : \"p\",\"token\":\"eyJhbGciOiJIUzI1NiJ9.abc.def\",\"accessToken\":\"tok2\"}";

        assertEquals(
                "{\"username\":\"John\",\"oldPassword\":\"***\",\"newPassword\":\"***\","
                        + "\"password\" : \"***\",\"token\":\"***\",\"accessToken\":\"***\"}",
                SensitiveDataMasker.maskJson(json)
        );
    }

    @Test
    void maskJson_keepsOtherFields() {
        String json = "{\"firstName\":\"Pass\",\"address\":\"Password Street\",\"tokenType\":\"Bearer\"}";

        assertEquals(json, SensitiveDataMasker.maskJson(json));
    }

    @Test
    void maskQuery_hidesPasswordAndTokenParameters() {
        assertEquals(
                "username=John&password=***&token=***&x=1",
                SensitiveDataMasker.maskQuery("username=John&password=secret&token=jwt123&x=1")
        );
        assertEquals("password=***", SensitiveDataMasker.maskQuery("password=secret"));
    }

    @Test
    void maskQuery_keepsOtherParameters() {
        assertEquals(
                "periodFrom=2026-11-01&trainerName=Anna",
                SensitiveDataMasker.maskQuery("periodFrom=2026-11-01&trainerName=Anna")
        );
    }
}
