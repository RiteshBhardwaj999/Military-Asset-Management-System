package com.example.militaryassetmanagementsystem;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end API tests against the seeded demo data (H2 in-memory). */
@SpringBootTest
@AutoConfigureMockMvc
class MilitaryAssetManagementSystemApplicationTests {

    @Autowired
    MockMvc mvc;

    // ------------------------------------------------------------------ helpers

    String login(String username, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + JsonPath.read(r.getResponse().getContentAsString(), "$.token");
    }

    String admin() throws Exception {
        return login("admin", "Admin@123");
    }

    long baseId(String token, String code) throws Exception {
        String body = mvc.perform(get("/api/bases").header("Authorization", token))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(body, "$[?(@.code == '" + code + "')].id");
        return ids.getFirst();
    }

    long equipmentId(String token, String name) throws Exception {
        String body = mvc.perform(get("/api/equipment-types").header("Authorization", token))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(body, "$[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    long available(String token, long base, long eq) throws Exception {
        String body = mvc.perform(get("/api/stock").param("baseId", "" + base).param("equipmentTypeId", "" + eq)
                .header("Authorization", token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.available")).longValue();
    }

    // ------------------------------------------------------------------ authentication

    @Test
    void loginRejectsBadPasswordAndUnauthenticatedCallsGet401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/purchases")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    // ------------------------------------------------------------------ RBAC

    @Test
    void logisticsOfficerIsLimitedToPurchasesAndTransfers() throws Exception {
        String token = login("logistics.alpha", "Logistics@123");
        mvc.perform(get("/api/purchases").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/transfers").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/dashboard/summary").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/assignments").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/expenditures").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", token)).andExpect(status().isForbidden());
    }

    @Test
    void baseCommanderIsScopedToOwnBase() throws Exception {
        String token = login("commander.alpha", "Commander@123");
        long alpha = baseId(token, "ALPHA");
        long bravo = baseId(token, "BRAVO");
        long rifle = equipmentId(token, "Assault Rifle 5.56mm");

        mvc.perform(get("/api/dashboard/summary").param("baseId", "" + bravo).header("Authorization", token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/dashboard/summary").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseId").value(alpha));

        // cannot record a purchase for another base
        mvc.perform(post("/api/purchases").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(purchaseJson(bravo, rifle, 5)))
                .andExpect(status().isForbidden());

        // every purchase they see belongs to their base
        String body = mvc.perform(get("/api/purchases").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> baseIds = JsonPath.read(body, "$[*].baseId");
        assertThat(baseIds).isNotEmpty().allMatch(id -> id == alpha);
    }

    // ------------------------------------------------------------------ balances & movements

    @Test
    void movementsUpdateDashboardAndBalanceEquationHolds() throws Exception {
        String token = admin();
        long charlie = baseId(token, "CHARLIE");
        long bravo = baseId(token, "BRAVO");
        long radio = equipmentId(token, "Field Radio");
        String today = LocalDate.now().toString();

        Map<String, Object> before = summary(token, charlie, radio, today);

        mvc.perform(post("/api/purchases").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(purchaseJson(charlie, radio, 40))).andExpect(status().isCreated());
        mvc.perform(post("/api/transfers").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fromBaseId":%d,"toBaseId":%d,"equipmentTypeId":%d,"quantity":10,"transferDate":"%s"}
                        """.formatted(charlie, bravo, radio, today))).andExpect(status().isCreated());
        mvc.perform(post("/api/assignments").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"baseId":%d,"equipmentTypeId":%d,"quantity":3,"personnelName":"Test Soldier",
                         "personnelId":"T-1","assignedDate":"%s"}
                        """.formatted(charlie, radio, today))).andExpect(status().isCreated());
        mvc.perform(post("/api/expenditures").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"baseId":%d,"equipmentTypeId":%d,"quantity":2,"expendedDate":"%s","reason":"Damaged"}
                        """.formatted(charlie, radio, today))).andExpect(status().isCreated());

        Map<String, Object> after = summary(token, charlie, radio, today);
        assertThat(num(after, "purchases") - num(before, "purchases")).isEqualTo(40);
        assertThat(num(after, "transferOut") - num(before, "transferOut")).isEqualTo(10);
        assertThat(num(after, "assigned") - num(before, "assigned")).isEqualTo(3);
        assertThat(num(after, "expended") - num(before, "expended")).isEqualTo(2);
        assertThat(num(after, "closingBalance") - num(before, "closingBalance")).isEqualTo(40 - 10 - 3 - 2);
        assertThat(num(after, "netMovement"))
                .isEqualTo(num(after, "purchases") + num(after, "transferIn") - num(after, "transferOut"));
        assertThat(num(after, "closingBalance")).isEqualTo(num(after, "openingBalance") + num(after, "netMovement")
                - num(after, "assigned") + num(after, "returned") - num(after, "expended"));
        assertThat(num(after, "closingBalance")).isEqualTo(available(token, charlie, radio));

        // net-movement drill-down agrees with the summary
        mvc.perform(get("/api/dashboard/net-movement").header("Authorization", token)
                        .param("baseId", "" + charlie).param("equipmentTypeId", "" + radio)
                        .param("startDate", today).param("endDate", today))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netMovement").value(num(after, "netMovement")));
    }

    @Test
    void transferBeyondAvailableStockIsRejected() throws Exception {
        String token = admin();
        long alpha = baseId(token, "ALPHA");
        long bravo = baseId(token, "BRAVO");
        long apc = equipmentId(token, "Armoured Personnel Carrier");
        long tooMany = available(token, alpha, apc) + 1;

        mvc.perform(post("/api/transfers").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromBaseId":%d,"toBaseId":%d,"equipmentTypeId":%d,"quantity":%d,"transferDate":"%s"}
                                """.formatted(alpha, bravo, apc, tooMany, LocalDate.now())))
                .andExpect(status().isConflict());
    }

    @Test
    void validationErrorsAreReportedPerField() throws Exception {
        mvc.perform(post("/api/purchases").header("Authorization", admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists())
                .andExpect(jsonPath("$.errors.baseId").exists());
    }

    // ------------------------------------------------------------------ audit

    @Test
    void transactionsAreWrittenToTheAuditLog() throws Exception {
        String token = admin();
        long alpha = baseId(token, "ALPHA");
        long pistol = equipmentId(token, "Pistol 9mm");
        mvc.perform(post("/api/purchases").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(purchaseJson(alpha, pistol, 7))).andExpect(status().isCreated());

        mvc.perform(get("/api/audit-logs").param("action", "PURCHASE_CREATED").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("admin"))
                .andExpect(jsonPath("$[0].entityType").value("Purchase"));
        mvc.perform(get("/api/audit-logs").param("action", "API_REQUEST").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].httpMethod").value("POST"));
    }

    // ------------------------------------------------------------------ utils

    private static String purchaseJson(long base, long eq, int qty) {
        return """
                {"baseId":%d,"equipmentTypeId":%d,"quantity":%d,"unitCost":10.50,"supplier":"Test",
                 "purchaseDate":"%s"}
                """.formatted(base, eq, qty, LocalDate.now());
    }

    private Map<String, Object> summary(String token, long base, long eq, String day) throws Exception {
        String body = mvc.perform(get("/api/dashboard/summary").header("Authorization", token)
                        .param("baseId", "" + base).param("equipmentTypeId", "" + eq)
                        .param("startDate", day).param("endDate", day))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.totals");
    }

    private static long num(Map<String, Object> m, String key) {
        return ((Number) m.get(key)).longValue();
    }
}
