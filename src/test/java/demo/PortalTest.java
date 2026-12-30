package demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
@Transactional
class PortalTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    final String group = "/api/groups/556100-0101";
    final String business = group+"/business/";

    @Test void sampleDataSurvivesRestartAndScopesChangeAcrossCompanies() throws Exception {
        db.update("delete from profiles where email='user1@company01.example.test'");
        new DemoData(db,true).install();
        assertEquals(505,db.queryForObject("select count(*) from profiles",Integer.class));
        assertEquals(3016,db.queryForObject("select count(*) from business_records",Integer.class));
        var robin = login("robin");
        mvc.perform(get("/api/groups/559200-1001/business/Billing").session(robin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/groups/559200-1002/business/Billing").session(robin)).andExpect(status().isOk());
        long expired = db.queryForObject("select id from invitations where email='invite4@company01.example.test'",Long.class);
        var guest = login("invite4@company01.example.test");
        mvc.perform(post("/api/invitations/"+expired+"/accept").session(guest)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/groups/559200-1001").session(guest)).andExpect(status().isForbidden());
    }

    @Test void invoicesEnforceRoleGroupAndRecordScope() throws Exception {
        var finance = login("maya");
        mvc.perform(get(business+"Billing").session(finance))
            .andExpect(jsonPath("$.records.length()").value(2))
            .andExpect(jsonPath("$.records[0].site").value("Gothenburg"));
        mvc.perform(get(business+"Orders").session(finance)).andExpect(status().isForbidden());
        mvc.perform(get(business+"Billing").session(login("staff"))).andExpect(status().isForbidden());
        mvc.perform(get(business+"Billing").session(login("oskar"))).andExpect(status().isForbidden());
        for (var row : db.queryForList("select id,org,site from business_records where app='Billing' and org like '556100-%'")) {
            boolean allowed = row.get("org").equals("556100-0101") && row.get("site").equals("Gothenburg");
            mvc.perform(get(business+"Billing/"+row.get("id")+"/download").session(finance))
                .andExpect(allowed ? status().isOk() : status().isForbidden());
        }
    }

    @Test void serviceActionsRequireCurrentGrants() throws Exception {
        var viewer = login("lars");
        var purchaser = login("sara");
        mvc.perform(get(business+"Subscriptions").session(viewer)).andExpect(jsonPath("$.records.length()").value(1));
        long subscription = db.queryForObject("select id from business_records where org='556100-0101' and site='Stockholm' and app='Subscriptions'",Long.class);
        String url = business+"Subscriptions/"+subscription;
        mvc.perform(put(url).session(viewer).contentType("application/json").content("{\"status\":\"Paused\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(put(url).session(login("elin")).contentType("application/json").content("{\"status\":\"Paused\"}"))
            .andExpect(status().isOk());
        String order = "{\"site\":\"Stockholm\",\"plan\":\"Business Mobile 50 GB\"}";
        mvc.perform(post(business+"Orders").session(purchaser).contentType("application/json")
            .content(order.replace("Business Mobile 50 GB","Office Fiber 1000"))).andExpect(status().isForbidden());
        mvc.perform(post(business+"Orders").session(purchaser).contentType("application/json").content(order))
            .andExpect(status().isOk());
        long id = db.queryForObject("select id from business_records where status='Submitted' and org='556100-0101'",Long.class);
        db.update("update profiles set roles='Viewer' where email='sara@example.test'");
        mvc.perform(put(business+"Orders/"+id).session(purchaser).contentType("application/json").content("{\"status\":\"Cancelled\"}"))
            .andExpect(status().isForbidden());
    }

    MockHttpSession login(String user) throws Exception {
        var session = new MockHttpSession();
        String email = user.contains("@") ? user : user+"@example.test";
        mvc.perform(post("/api/session").session(session).contentType("application/json")
            .content("{\"email\":\""+email+"\",\"verified\":true}")).andExpect(status().isOk());
        return session;
    }

    @Test void acceptanceRequiresRecipientAndPendingInvitation() throws Exception {
        long id = db.queryForObject("select id from invitations where email='ida@example.test'",Long.class);
        String path = "/api/invitations/"+id+"/accept";
        mvc.perform(post(path).session(login("elin"))).andExpect(status().isForbidden());
        var ida = login("ida");
        mvc.perform(get(group).session(ida)).andExpect(status().isForbidden());
        mvc.perform(post(path).session(ida)).andExpect(status().isOk());
        mvc.perform(get(group).session(ida)).andExpect(jsonPath("$.people.length()").value(1));
        mvc.perform(post(path).session(ida)).andExpect(status().isBadRequest());
    }

    @Test void delegatedAdminMayOnlyInviteWithinScope() throws Exception {
        var admin = login("oskar");
        mvc.perform(get("/api/groups/556100-0102").session(admin)).andExpect(status().isForbidden());
        String payload = """
            {"name":"Ali","email":"ali@example.test","roles":["Viewer"],"sites":["Stockholm"],
             "products":["Mobile"],"apps":["Orders"]}
            """;
        mvc.perform(post(group+"/invitations").session(admin).contentType("application/json")
            .content(payload.replace("Stockholm","Gothenburg"))).andExpect(status().isForbidden());
        mvc.perform(post(group+"/invitations").session(admin).contentType("application/json")
            .content(payload)).andExpect(status().isOk());
        long id = db.queryForObject("select id from invitations where email='ali@example.test'",Long.class);
        mvc.perform(delete(group+"/invitations/"+id).session(admin)).andExpect(status().isOk());
        mvc.perform(post("/api/invitations/"+id+"/accept").session(login("ali"))).andExpect(status().isBadRequest());
    }

    @Test void manualApplicationsNeedStaffWhileSignatoriesQualifyImmediately() throws Exception {
        var alex = login("alex");
        for (String org : new String[]{"556100-0103","556100-0104"}) {
            mvc.perform(post("/api/registrations").session(alex).contentType("application/json")
                .content("{\"name\":\"Alex\",\"org\":\""+org+"\"}")).andExpect(status().isOk());
        }
        mvc.perform(get("/api/groups/556100-0103").session(alex)).andExpect(status().isOk());
        mvc.perform(get("/api/groups/556100-0104").session(alex)).andExpect(status().isForbidden());
        long id = db.queryForObject("select id from registrations where status='Pending' and org='556100-0104'",Long.class);
        String path = "/api/registrations/"+id+"/decision";
        mvc.perform(post(path).session(alex).contentType("application/json").content("{\"approve\":true}"))
            .andExpect(status().isForbidden());
        mvc.perform(post(path).session(login("staff")).contentType("application/json").content("{\"approve\":true}"))
            .andExpect(status().isOk());
        assertEquals(1, db.queryForObject("select count(*) from profiles where org='556100-0104'",Integer.class));
    }
}
