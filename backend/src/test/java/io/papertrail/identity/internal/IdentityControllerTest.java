package io.papertrail.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.papertrail.identity.SignedInUser;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Sign-in with a real token filter, but without Keycloak. */
@ExtendWith(OutputCaptureExtension.class)
@WebMvcTest(IdentityController.class)
@Import({SecurityConfiguration.class, SignedInUser.class})
class IdentityControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder decoder;

    @Test
    void returnsTheSignedInUser() throws Exception {
        when(decoder.decode("token")).thenReturn(Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("42")
                .claim("preferred_username", "fiona")
                .claim("name", "Fiona Fire")
                .claim("realm_access", Map.of("roles", List.of("offline_access", "DEPT_REVIEWER")))
                .claim("groups", List.of("dept-heritage", "dept-fire"))
                .build());

        mvc.perform(get("/api/me").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "id": "42",
                          "username": "fiona",
                          "displayName": "Fiona Fire",
                          "roles": ["DEPT_REVIEWER"],
                          "groups": ["dept-fire", "dept-heritage"]
                        }
                        """));
    }

    @Test
    void rejectsAnonymousCalls(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());

        assertThat(output).contains("GET /api/me was refused with 401");
    }

    @Test
    void aRefusedTokenIsWrittenDownWithTheReasonButWithoutTheToken(CapturedOutput output) throws Exception {
        when(decoder.decode("old-token")).thenThrow(new BadJwtException("Jwt expired yesterday"));

        mvc.perform(get("/api/me").header("Authorization", "Bearer old-token")).andExpect(status().isUnauthorized());

        assertThat(output).contains("GET /api/me was refused with 401", "Jwt expired yesterday");
        assertThat(output).doesNotContain("old-token");
    }
}
