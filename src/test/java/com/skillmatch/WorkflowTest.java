package com.skillmatch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static com.skillmatch.Values.view;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties={
    "app.jwt.secret=only-for-test-cases-46-byte-secret-key",
    "app.demo-mail=true",
    "app.admin.email=admin@example.test",
    "app.admin.password=Admin-test!2026",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class WorkflowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Jobs jobs;
    @Autowired Interviews interviews;

    @DynamicPropertySource
    static void databases(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",() -> System.getProperty("test.db.url","jdbc:h2:mem:skillmatch;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        registry.add("spring.datasource.username",() -> System.getProperty("test.db.username","sa"));
        registry.add("spring.datasource.password",() -> System.getProperty("test.db.password",""));
        registry.add("app.storage",() -> "target/test-uploads");
    }

    @Test
    void rendersMvcPagesAndProtectsApi() throws Exception {
        for(String path:new String[]{"/","/login","/register","/forgot-password","/verify","/reset-password","/access-denied","/workspace","/workspace/profile"}) {
            var result=mvc.perform(get(path)).andReturn().getResponse();
            assertEquals(200,result.getStatus(),path);
            assertTrue(result.getContentAsString().contains("SkillMatch"));
        }
        request(get("/api/admin/dashboard"),null,null,401);
    }

    @Test
    void moderatedHiringWorkflowWithOwnershipAndFileChecks() throws Exception {
        String admin=login("admin@example.test","Admin-test!2026");
        String candidate=register("candidates","Candidate","candidate@example.test");
        String recruiter=register("recruiters","Recruiter","recruiter@example.test");
        String outsider=register("recruiters","Other recruiter","outsider@example.test");
        request(get("/api/admin/dashboard"),candidate,null,403);
        request(get("/api/recruiter/jobs"),candidate,null,403);
        request(post("/api/candidates/activate"),candidate,null,400);

        long company=id(request(post("/api/recruiter/companies"),recruiter,view("name","Cedar Lab","industry","Technology",
            "location","Remote","description","Engineering team","phone","555-0100","designation","Lead Recruiter","evidence","Registration 2741"),201));
        long job=id(request(post("/api/jobs"),recruiter,job(company,"Java Developer"),201));
        request(post("/api/recruiter/jobs/"+job+"/submit"),recruiter,Map.of(),403);
        request(post("/api/recruiter/companies/"+company+"/submit"),recruiter,null,200);
        request(patch("/api/admin/companies/"+company+"/verify"),admin,Map.of(),200);
        request(post("/api/recruiter/jobs/"+job+"/submit"),recruiter,Map.of(),200);
        request(patch("/api/admin/jobs/"+job+"/approve"),admin,Map.of(),200);
        request(post("/api/recruiter/jobs/"+job+"/publish"),recruiter,Map.of(),200);
        assertEquals(1,request(get("/api/jobs?skill=java&experience=2&salaryMin=40000"),candidate,null,200).get("total").asInt());
        assertEquals(0,request(get("/api/jobs?location=Moon"),candidate,null,200).get("total").asInt());
        request(post("/api/applications"),candidate,view("jobId",job),403);
        request(put("/api/candidates/saved/"+job),candidate,null,204);
        assertEquals(1,request(get("/api/candidates/saved"),candidate,null,200).size());
        request(delete("/api/candidates/saved/"+job),candidate,null,204);

        var education=java.util.List.of(view("qualification","BSc","college","Cedar University"));
        var skills=java.util.List.of(view("name"," JAVA ","type","TECHNICAL","proficiency","INTERMEDIATE"));
        var profile=view("name","Candidate","phone","555-0101","city","Oxford","state","Oxfordshire",
            "years",2,"careerStage","EXPERIENCED","skills",skills,"education",education);
        request(put("/api/candidates/profile"),candidate,profile,200);
        request(multipart("/api/files").file(new MockMultipartFile("file","fake.pdf","application/pdf","fake".getBytes()))
            .param("purpose","resume"),candidate,null,400);
        long resume=upload(candidate,"resume.pdf");
        long newResume=upload(candidate,"resume-v2.pdf");
        assertEquals(2,request(get("/api/files?purpose=resume"),candidate,null,200).size());
        var readiness=request(post("/api/candidates/activate"),candidate,null,200);
        assertEquals("ACTIVE",readiness.get("state").asText());
        assertEquals(newResume,readiness.get("resumeId").asLong());
        assertEquals(50,request(get("/api/candidates/match/"+job),candidate,null,200).get("score").asInt());

        long application=id(request(post("/api/applications"),candidate,view("jobId",job),201));
        request(post("/api/applications"),candidate,view("jobId",job),409);
        request(get("/api/applications/"+application),outsider,null,403);
        request(get("/api/files/"+resume),outsider,null,403);
        request(get("/api/files/"+resume),admin,null,403);
        var download=mvc.perform(get("/api/files/"+resume).header("Authorization","Bearer "+recruiter)).andReturn().getResponse();
        assertEquals(200,download.getStatus());
        assertEquals("application/pdf",download.getContentType());
        assertTrue(download.getContentAsString().startsWith("%PDF"));
        request(patch("/api/applications/"+application+"/status"),candidate,view("status","SHORTLISTED"),403);
        request(patch("/api/applications/"+application+"/status"),recruiter,view("status","SELECTED"),409);
        request(patch("/api/applications/"+application+"/status"),recruiter,view("status","SHORTLISTED"),200);

        String route="/api/recruiter/applicants/"+application+"/interviews";
        var schedule=view("time",LocalDateTime.now(ZoneOffset.UTC).plusDays(2).withNano(0).toString(),"zone","UTC",
            "mode","VIRTUAL","venue","https://example.test/meet","instructions","Bring portfolio");
        long interview=id(request(post(route),recruiter,schedule,201));
        request(patch(route+"/"+interview+"/cancel"),recruiter,view("reason","Calendar conflict"),200);
        long next=id(request(post(route),recruiter,schedule,201));
        schedule.put("reason","New time");
        request(patch(route+"/"+next+"/reschedule"),recruiter,schedule,200);
        var savedInterview=interviews.findById(next).orElseThrow();
        savedInterview.starts=Instant.now().minusSeconds(60);
        interviews.save(savedInterview);
        request(patch(route+"/"+next+"/complete"),recruiter,view("feedback","Internal feedback"),200);
        request(patch("/api/applications/"+application+"/status"),recruiter,view("status","SELECTED"),200);
        var finalApplication=request(get("/api/applications/"+application),candidate,null,200);
        assertEquals("SELECTED",finalApplication.get("status").asText());
        assertEquals(7,finalApplication.get("history").size());
        assertTrue(finalApplication.get("interviews").get(0).get("feedback").isNull());
        assertTrue(request(get("/api/notifications"),candidate,null,200).size()>3);
        assertEquals(1,request(get("/api/dashboard"),recruiter,null,200).get("metrics").get("Completed interviews").asInt());
        assertTrue(request(get("/api/admin/audit"),admin,null,200).get("total").asInt()>0);

        var expired=jobs.findById(job).orElseThrow();
        expired.deadline=JobService.today().minusDays(1);
        jobs.save(expired);
        request(post("/api/applications"),candidate,view("jobId",job),409);
        assertEquals(0,request(get("/api/jobs"),candidate,null,200).get("total").asInt());
        request(post("/api/candidates/deactivate"),candidate,null,200);
        assertEquals(1,request(get("/api/applications"),candidate,null,200).get("total").asInt());

        long second=id(request(post("/api/jobs"),recruiter,job(company,"Rejected posting"),201));
        request(post("/api/recruiter/jobs/"+second+"/submit"),recruiter,Map.of(),200);
        request(patch("/api/admin/jobs/"+second+"/reject"),admin,view("reason","Policy concern"),200);
        request(get("/api/jobs/"+second),candidate,null,404);
    }

    @Test
    void docxTextPreviewAndOriginalDownload() throws Exception {
        String candidate=register("candidates","Document user","document@example.test");
        var bytes=new java.io.ByteArrayOutputStream();
        try(var archive=new java.util.zip.ZipOutputStream(bytes)) {
            archive.putNextEntry(new java.util.zip.ZipEntry("[Content_Types].xml"));
            archive.write("""
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Override PartName="/word/document.xml"
                    ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                </Types>
                """.getBytes());
            archive.closeEntry();
            archive.putNextEntry(new java.util.zip.ZipEntry("word/document.xml"));
            archive.write("""
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                <w:body><w:p><w:r><w:t>Candidate experience</w:t></w:r></w:p></w:body></w:document>
                """.getBytes());
            archive.closeEntry();
        }
        long id=id(request(multipart("/api/files").file(new MockMultipartFile("file","resume.docx",
            "application/octet-stream",bytes.toByteArray())).param("purpose","resume"),candidate,null,201));
        var preview=mvc.perform(get("/api/files/"+id+"?preview=true").header("Authorization","Bearer "+candidate)).andReturn().getResponse();
        assertEquals(200,preview.getStatus());
        assertTrue(preview.getContentType().startsWith("text/plain"));
        assertEquals("Candidate experience",preview.getContentAsString().strip());
        var original=mvc.perform(get("/api/files/"+id).header("Authorization","Bearer "+candidate)).andReturn().getResponse();
        assertArrayEquals(bytes.toByteArray(),original.getContentAsByteArray());
    }

    @Test
    void resetIsSingleUseAndRevokesOldToken() throws Exception {
        String old=register("candidates","Reset user","reset@example.test");
        String reset=token(request(post("/api/auth/forgot"),null,view("email","reset@example.test"),200));
        var body=view("token",reset,"password","Fresh-password-2026");
        request(post("/api/auth/reset"),null,body,204);
        request(post("/api/auth/reset"),null,body,400);
        request(get("/api/auth/me"),old,null,401);
        assertNotNull(login("reset@example.test","Fresh-password-2026"));
    }

    private long upload(String candidate,String name) throws Exception {
        return id(request(multipart("/api/files").file(new MockMultipartFile("file",name,"application/pdf","%PDF-1.4\n%%EOF".getBytes()))
            .param("purpose","resume"),candidate,null,201));
    }

    private Map<String,Object> job(long company,String title) {
        return view("companyId",company,"title",title,"location","Remote","employment","FULL_TIME","deadline",JobService.today().plusDays(7).toString(),
            "experienceMin",0,"experienceMax",4,"salaryMin",45000,"salaryMax",90000,"vacancies",2,"skills","Java, Spring",
            "description","Develop applications","responsibilities","Implement APIs","education","BSc");
    }

    private String register(String route,String name,String email) throws Exception {
        String verification=token(request(post("/api/"+route+"/register"),null,view("name",name,"email",email,"password","Test-user!2026"),201));
        request(post("/api/auth/verify"),null,view("token",verification),204);
        return login(email,"Test-user!2026");
    }

    private String login(String email,String password) throws Exception {
        return request(post("/api/auth/login"),null,view("email",email,"password",password),200).get("token").asText();
    }

    private String token(JsonNode data) { return data.get("demoLink").asText().split("token=")[1]; }
    private long id(JsonNode data) { return data.get("id").asLong(); }

    private JsonNode request(MockHttpServletRequestBuilder request,String token,Map<String,Object> body,int expected) throws Exception {
        if(token!=null) request.header("Authorization","Bearer "+token);
        if(body!=null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var response=mvc.perform(request).andReturn().getResponse();
        assertEquals(expected,response.getStatus(),response.getContentAsString());
        return response.getContentAsByteArray().length==0?null:json.readTree(response.getContentAsByteArray());
    }
}
