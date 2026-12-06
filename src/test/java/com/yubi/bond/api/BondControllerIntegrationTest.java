package com.yubi.bond.api;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class BondControllerIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private static final String EXCEL_BOND = """
            {"faceValue":100,"couponRate":0.0575,"frequency":2,"maturityDate":"2017-11-15",
             "settlementDate":"2008-02-15","dayCount":"THIRTY_360_BOND_BASIS","yield":0.065}""";

    @Test
    void pricesReferenceBond() throws Exception {
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(EXCEL_BOND))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleanPricePer100", closeTo(94.634362, 1e-6)))
                .andExpect(jsonPath("$.accruedInterest", closeTo(1.4375, 1e-9)))
                .andExpect(jsonPath("$.dirtyPrice", closeTo(96.07186162, 1e-9)))
                .andExpect(jsonPath("$.cashFlows.length()").value(20))
                .andExpect(jsonPath("$.nextCouponDate").value("2008-05-15"));
    }

    @Test
    void cashFlowsCanBeOmitted() throws Exception {
        String body = EXCEL_BOND.replace("\"yield\":0.065", "\"yield\":0.065,\"includeCashFlows\":false");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cashFlows.length()").value(0));
    }

    @Test
    void sensitivityReturnsDefaultShifts() throws Exception {
        String body = "{\"bond\":" + EXCEL_BOND + "}";
        mvc.perform(post("/api/v1/bonds/sensitivity").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points.length()").value(8))
                .andExpect(jsonPath("$.points[0].shiftBps").value(-100));
    }

    @Test
    void invalidFrequencyIsRejectedWith400() throws Exception {
        String body = EXCEL_BOND.replace("\"frequency\":2", "\"frequency\":3");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("frequency")));
    }

    @Test
    void settlementAfterMaturityIsRejectedWith400() throws Exception {
        String body = EXCEL_BOND.replace("2008-02-15", "2018-01-01");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedDayCountIsRejectedWith400() throws Exception {
        String body = EXCEL_BOND.replace("THIRTY_360_BOND_BASIS", "ACT/365F");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Unsupported")));
    }

    @Test
    void missingFieldIsRejectedWith400() throws Exception {
        String body = EXCEL_BOND.replace("\"faceValue\":100,", "");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("faceValue")));
    }

    @Test
    void malformedDateIsRejectedWith400() throws Exception {
        String body = EXCEL_BOND.replace("2017-11-15", "15/11/2017");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void marketQuoteCanSupplyTheYield() throws Exception {
        String body = EXCEL_BOND.replace("\"yield\":0.065",
                "\"marketQuote\":{\"yield\":0.065,\"observedAt\":\"2026-12-05T10:15:30Z\",\"source\":\"DESK-1\"}");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleanPricePer100", closeTo(94.634362, 1e-6)));
    }

    @Test
    void yieldAndMarketQuoteTogetherAreRejected() throws Exception {
        String body = EXCEL_BOND.replace("\"yield\":0.065",
                "\"yield\":0.065,\"marketQuote\":{\"yield\":0.065,\"observedAt\":\"2026-12-05T10:15:30Z\",\"source\":\"DESK-1\"}");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("exactly one")));
    }

    @Test
    void neitherYieldNorMarketQuoteIsRejected() throws Exception {
        String body = EXCEL_BOND.replace(",\"yield\":0.065", "");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void futureDatedOrBadSourceQuoteIsRejected() throws Exception {
        String future = EXCEL_BOND.replace("\"yield\":0.065",
                "\"marketQuote\":{\"yield\":0.065,\"observedAt\":\"2999-01-01T00:00:00Z\",\"source\":\"DESK-1\"}");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(future))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("future")));
        String badSource = EXCEL_BOND.replace("\"yield\":0.065",
                "\"marketQuote\":{\"yield\":0.065,\"observedAt\":\"2026-12-05T10:15:30Z\",\"source\":\"bad source!\"}");
        mvc.perform(post("/api/v1/bonds/price").contentType(MediaType.APPLICATION_JSON).content(badSource))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("source")));
    }

    @Test
    void openApiDocumentIsServed() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/v1/bonds/price")));
    }
}
