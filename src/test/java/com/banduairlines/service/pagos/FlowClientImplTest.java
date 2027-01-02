package com.banduairlines.service.pagos;

import com.banduairlines.dto.pagos.FlowPaymentCreateResponse;
import com.banduairlines.exception.ServicioExternoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class FlowClientImplTest {

    private MockRestServiceServer mockServer;
    private FlowClientImpl flowClient;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder();
        this.mockServer = MockRestServiceServer.createServer(builder);
        this.flowClient = new FlowClientImpl("test-api-key", "test-secret-key", "https://sandbox.flow.cl/api", builder);
    }

    @Test
    void crearPago_200Ok_ReturnsResponse() {
        String json = "{\"url\":\"https://pay.flow.cl\", \"token\":\"tok123\", \"flowOrder\":12345}";
        mockServer.expect(requestTo("https://sandbox.flow.cl/api/payment/create"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", MediaType.APPLICATION_FORM_URLENCODED_VALUE))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("s=")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        FlowPaymentCreateResponse resp = flowClient.crearPago("ord1", "sub", 100, "e@e.cl", "u1", "u2", 30L);
        
        assertEquals("tok123", resp.token());
        assertEquals(12345L, resp.flowOrder());
        mockServer.verify();
    }

    @Test
    void crearPago_302Found_ThrowsException() {
        mockServer.expect(requestTo("https://sandbox.flow.cl/api/payment/create"))
                .andRespond(withStatus(HttpStatus.FOUND).header("Location", "https://web.flow.cl/"));

        assertThrows(ServicioExternoException.class, () -> flowClient.crearPago("ord1", "sub", 100, "e@e.cl", "u1", "u2", 30L));
    }

    @Test
    void crearPago_400BadRequest_ThrowsException() {
        mockServer.expect(requestTo("https://sandbox.flow.cl/api/payment/create"))
                .andRespond(withBadRequest().body("{\"message\":\"error\"}"));

        assertThrows(ServicioExternoException.class, () -> flowClient.crearPago("ord1", "sub", 100, "e@e.cl", "u1", "u2", 30L));
    }
}
