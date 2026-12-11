package com.skillmatch;

import java.security.Principal;
import java.io.IOException;
import java.util.*;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
class WorkspaceApi {
    final Access access;
    final JobService jobs;
    final RecruitmentService recruitment;
    final DashboardService dashboard;
    final FileService files;

    WorkspaceApi(Access access,JobService jobs,RecruitmentService recruitment,DashboardService dashboard,FileService files) {
        this.access=access;
        this.jobs=jobs;
        this.recruitment=recruitment;
        this.dashboard=dashboard;
        this.files=files;
    }
    @GetMapping("/jobs")
    Map<String,Object> jobs(Principal p,@RequestParam Map<String,String> params,@RequestParam(defaultValue="0") int page) {
        Access.role(access.user(p),Role.CANDIDATE);
        return jobs.browse(params,page);
    }
    @GetMapping("/jobs/{id}")
    Map<String,Object> job(Principal p,@PathVariable long id) { return jobs.detail(access.user(p),id); }
    @PostMapping("/jobs") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> create(Principal p,@RequestBody Map<String,Object> data) {
        return jobs.editJob(access.user(p),null,data);
    }
    @GetMapping("/dashboard")
    Map<String,Object> dashboard(Principal p) { return dashboard.dashboard(access.user(p)); }
    @GetMapping("/applications")
    Map<String,Object> applications(Principal p,@RequestParam(required=false) String status,@RequestParam(required=false) Long jobId,
                                     @RequestParam(defaultValue="0") int page) {
        return recruitment.list(access.user(p),status,jobId,page);
    }
    @PostMapping("/applications") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> apply(Principal p,@RequestBody Map<String,Object> data) {
        return recruitment.apply(access.user(p),Values.id(data,"jobId"));
    }
    @GetMapping("/applications/{id}")
    Map<String,Object> application(Principal p,@PathVariable long id) { return recruitment.detail(access.user(p),id); }
    @PatchMapping("/applications/{id}/status")
    Map<String,Object> status(Principal p,@PathVariable long id,@RequestBody Map<String,Object> data) {
        return recruitment.change(access.user(p),id,data);
    }
    @GetMapping("/interviews")
    List<Map<String,Object>> interviews(Principal p) { return recruitment.interviewList(access.user(p)); }
    @GetMapping("/notifications")
    List<Map<String,Object>> notices(Principal p) { return dashboard.notices(access.user(p)); }
    @PatchMapping("/notifications/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void mark(Principal p,@PathVariable long id) { dashboard.mark(access.user(p),id); }
    @GetMapping("/files")
    List<Map<String,Object>> files(Principal p,@RequestParam String purpose,@RequestParam(required=false) Long subject) {
        return files.list(access.user(p),purpose,subject);
    }
    @PostMapping(value="/files",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> upload(Principal p,@RequestParam String purpose,@RequestParam(required=false) Long subject,
                              @RequestParam MultipartFile file) throws IOException {
        return files.upload(access.user(p),purpose,subject,file);
    }
    @GetMapping("/files/{id}")
    ResponseEntity<Resource> file(Principal p,@PathVariable long id,@RequestParam(defaultValue="false") boolean preview) {
        return files.download(access.user(p),id,preview);
    }
}
