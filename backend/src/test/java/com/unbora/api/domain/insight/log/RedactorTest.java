package com.unbora.api.domain.insight.log;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedactorTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            postgresql://unbora:segredo1@postgres:5432/unbora | postgresql://unbora:***@postgres:5432/unbora
            Authorization: Bearer abc.def-123 | Authorization: Bearer ***
            password=segredo1 user=ana | password=*** user=ana
            GET /x?key=segredo1&city=Natal | GET /x?key=***&city=Natal
            conta ana.maria@exemplo.com.br criada | conta a***@exemplo.com.br criada
            {"access_token":"segredo1","city":"Natal"} | {"access_token":"***","city":"Natal"}
            10.1.2.3 - GET /home | 10.1.*.* - GET /home
            IP=2804:14c:65d1::8, 20:50:58 | IP=***, 20:50:58
            Lugar encontrado em Natal | Lugar encontrado em Natal
            """)
    void escondeSegredoEMantemOResto(String text, String clean) {
        assertEquals(clean, Redactor.clean(text, 500));
    }
}
