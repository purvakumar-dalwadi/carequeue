package com.carequeue.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carequeue.common.ClockProvider;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.exception.GlobalExceptionHandler;
import com.carequeue.security.JwtAuthenticationFilter;
import com.carequeue.service.ClinicService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = ClinicController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, ClockProvider.class})
class ClinicControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ClinicService clinicService;

    @Test
    void getClinicReturnsSingletonConfig() throws Exception {
        ClinicResponse resp = new ClinicResponse(
                (short) 1, "CareQueue Outpatient Clinic", null, null, null,
                "Asia/Kolkata", "{}", 10, 30, 15, 20, true, true, 2, 30, Instant.now()
        );
        when(clinicService.getSingleton()).thenReturn(resp);

        mockMvc.perform(get("/api/v1/clinic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("CareQueue Outpatient Clinic"))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"));
    }
}
