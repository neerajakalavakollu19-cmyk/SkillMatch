package com.skillmatch;

import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/recruiter")
class RecruiterController {
    final Access access;
    final JobService jobs;
    final RecruitmentService recruitment;
    final DashboardService dashboard;

    RecruiterController(Access access,JobService jobs,RecruitmentService recruitment,DashboardService dashboard) {
        this.access=access;
        this.jobs=jobs;
        this.recruitment=recruitment;
        this.dashboard=dashboard;
    }
    @GetMapping("/jobs")
    List<Map<String,Object>> jobs(Principal p) { return jobs.ownJobs(access.user(p)); }
    @PutMapping("/jobs/{id}")
    Map<String,Object> editJob(Principal p,@PathVariable long id,@RequestBody Map<String,Object> data) {
        return jobs.editJob(access.user(p),id,data);
    }
    @PostMapping("/jobs/{id}/{action}")
    Map<String,Object> jobAction(Principal p,@PathVariable long id,@PathVariable String action,@RequestBody Map<String,Object> data) {
        return jobs.jobAction(access.user(p),id,action,data);
    }
    @GetMapping("/companies")
    List<Map<String,Object>> companies(Principal p) { return jobs.ownCompanies(access.user(p)); }
    @PostMapping("/companies") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> add(Principal p,@RequestBody Map<String,Object> data) { return jobs.editCompany(access.user(p),null,data); }
    @PutMapping("/companies/{id}")
    Map<String,Object> edit(Principal p,@PathVariable long id,@RequestBody Map<String,Object> data) {
        return jobs.editCompany(access.user(p),id,data);
    }
    @PostMapping("/companies/{id}/submit")
    Map<String,Object> submit(Principal p,@PathVariable long id) {
        return jobs.companyAction(access.user(p),id,"submit",Map.of());
    }
    @GetMapping("/applicants")
    Map<String,Object> applicants(Principal p,@RequestParam(required=false) String status,@RequestParam(required=false) Long jobId,
                                  @RequestParam(defaultValue="0") int page) {
        return recruitment.list(access.user(p),status,jobId,page);
    }
    @PostMapping("/applicants/{id}/interviews") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> schedule(Principal p,@PathVariable long id,@RequestBody Map<String,Object> data) {
        return recruitment.manageInterview(access.user(p),id,null,"schedule",data);
    }
    @PatchMapping("/applicants/{id}/interviews/{interviewId}/{action}")
    Map<String,Object> interview(Principal p,@PathVariable long id,@PathVariable long interviewId,@PathVariable String action,
                                 @RequestBody Map<String,Object> data) {
        return recruitment.manageInterview(access.user(p),id,interviewId,action,data);
    }
    @GetMapping("/reports")
    Map<String,Object> reports(Principal p) { return dashboard.report(access.user(p)); }
}
