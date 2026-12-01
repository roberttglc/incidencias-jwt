package com.example.incidenciasjwt;

import com.example.incidenciasjwt.model.EstadoIncidencia;
import com.example.incidenciasjwt.model.Rol;
import com.example.incidenciasjwt.model.Usuario;
import com.example.incidenciasjwt.repository.IncidenciaRepository;
import com.example.incidenciasjwt.repository.UsuarioRepository;
import com.example.incidenciasjwt.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class IncidenciasJwtIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private IncidenciaRepository incidenciaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        incidenciaRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        String body = String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void rutasProtegidasSinTokenDevuelven401() throws Exception {
        mockMvc.perform(get("/api/incidencias"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInvalidoOCaducadoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/incidencias")
                        .header("Authorization", "Bearer token.invalido.falso"))
                .andExpect(status().isUnauthorized());

        String tokenCaducado = Jwts.builder()
                .subject("ana")
                .claim("id", 1L)
                .claim("roles", List.of("ROLE_USER"))
                .claim("nombre", "Ana")
                .issuedAt(new Date(System.currentTimeMillis() - 100000))
                .expiration(new Date(System.currentTimeMillis() - 1000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)))
                .compact();

        mockMvc.perform(get("/api/incidencias")
                        .header("Authorization", "Bearer " + tokenCaducado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registroAsignaRoleUserYLoginIncluyeClaimsEsperados() throws Exception {
        String registroJson = """
                {
                  "username": "ana",
                  "nombre": "Ana Garcia",
                  "password": "secreto123",
                  "rol": "ROLE_ADMIN"
                }
                """;

        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registroJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("ROLE_USER"));

        Usuario ana = usuarioRepository.findByUsername("ana").orElseThrow();
        assertThat(ana.getRol()).isEqualTo(Rol.ROLE_USER);
        assertThat(passwordEncoder.matches("secreto123", ana.getPassword())).isTrue();

        String token = loginAndGetToken("ana", "secreto123");
        Claims claims = jwtService.extraerClaims(token);
        assertThat(claims.getSubject()).isEqualTo("ana");
        assertThat(claims.get("id", Long.class)).isEqualTo(ana.getId());
        assertThat(claims.get("nombre", String.class)).isEqualTo("Ana Garcia");
        assertThat(claims.get("roles", List.class)).containsExactly("ROLE_USER");
        assertThat(claims.getExpiration()).isAfter(new Date());
    }

    @Test
    void flujoCompletoDeRolesYAutoriaDeIncidencias() throws Exception {
        Usuario ana = usuarioRepository.save(new Usuario("ana", "Ana", passwordEncoder.encode("1234"), Rol.ROLE_USER));
        Usuario luis = usuarioRepository.save(new Usuario("luis", "Luis", passwordEncoder.encode("1234"), Rol.ROLE_USER));
        Usuario tecnico = usuarioRepository.save(new Usuario("tec1", "Carlos Tecnico", passwordEncoder.encode("1234"), Rol.ROLE_TECNICO));
        Usuario admin = usuarioRepository.save(new Usuario("admin", "Admin Centro", passwordEncoder.encode("1234"), Rol.ROLE_ADMIN));

        String tokenAna = loginAndGetToken("ana", "1234");
        String tokenLuis = loginAndGetToken("luis", "1234");
        String tokenTecnico = loginAndGetToken("tec1", "1234");
        String tokenAdmin = loginAndGetToken("admin", "1234");

        // Ana crea incidencia (autor debe ser Ana aunque intentara otra cosa)
        MvcResult resAna = mockMvc.perform(post("/api/incidencias")
                        .header("Authorization", "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Proyector roto\",\"descripcion\":\"No enciende en el aula 102\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autorUsername").value("ana"))
                .andExpect(jsonPath("$.estado").value(EstadoIncidencia.ABIERTA.name()))
                .andReturn();

        Long idIncidenciaAna = objectMapper.readTree(resAna.getResponse().getContentAsString()).get("id").asLong();

        // Luis crea incidencia
        MvcResult resLuis = mockMvc.perform(post("/api/incidencias")
                        .header("Authorization", "Bearer " + tokenLuis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Teclado sin tecla\",\"descripcion\":\"Falta la tecla Enter en PC 4\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autorUsername").value("luis"))
                .andReturn();

        Long idIncidenciaLuis = objectMapper.readTree(resLuis.getResponse().getContentAsString()).get("id").asLong();

        // Ana solo ve su incidencia en el listado
        mockMvc.perform(get("/api/incidencias")
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(idIncidenciaAna));

        // Ana puede ver la suya por ID, pero no la de Luis (403)
        mockMvc.perform(get("/api/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/incidencias/" + idIncidenciaLuis)
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isForbidden());

        // Usuario basico no puede cambiar estado ni eliminar ni ver usuarios
        mockMvc.perform(patch("/api/incidencias/" + idIncidenciaAna + "/estado")
                        .header("Authorization", "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_PROCESO\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isForbidden());

        // Tecnico ve todas y cambia estado, pero no puede eliminar ni gestionar usuarios
        mockMvc.perform(get("/api/incidencias")
                        .header("Authorization", "Bearer " + tokenTecnico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenTecnico))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/incidencias/" + idIncidenciaAna + "/estado")
                        .header("Authorization", "Bearer " + tokenTecnico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_PROCESO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"));

        mockMvc.perform(delete("/api/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenTecnico))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/usuarios/" + luis.getId() + "/rol")
                        .header("Authorization", "Bearer " + tokenTecnico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"ROLE_ADMIN\"}"))
                .andExpect(status().isForbidden());

        // Admin consulta usuarios, valida rol y cambia rol; y elimina incidencia
        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        mockMvc.perform(patch("/api/usuarios/" + luis.getId() + "/rol")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"ROLE_SUPER\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/usuarios/" + luis.getId() + "/rol")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"ROLE_TECNICO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ROLE_TECNICO"));

        mockMvc.perform(delete("/api/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNoContent());

        assertThat(incidenciaRepository.existsById(idIncidenciaAna)).isFalse();
        assertThat(tecnico.getId()).isNotNull();
        assertThat(admin.getId()).isNotNull();
    }
}
