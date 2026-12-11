package com.skillmatch;

import java.security.Principal;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
class AdminController {
    final Access access;
    final JobService jobs;
    final DashboardService dashboard;
    AdminController(Access access,JobService jobs,DashboardService dashboard) {
        this.access=access;
        this.jobs=jobs;
        this.dashboard=dashboard;
    }
    @GetMapping("/dashboard")
    Map<String,Object> dashboard(Principal p) { return dashboard.dashboard(access.user(p)); }
    @GetMapping({"/candidates","/recruiters"})
    Map<String,Object> accounts(jakarta.servlet.http.HttpServletRequest request,@RequestParam(defaultValue="") String q,
                                @RequestParam(defaultValue="0") int page) {
        return dashboard.accounts(request.getRequestURI().endsWith("/candidates")?Role.CANDIDATE:Role.RECRUITER,q,page);
    }
    @PatchMapping("/accounts/{id}")
    Map<String,Object> accountStatus(Principal p,@PathVariable long id,@RequestBody Map<String,Object> data) {
        return dashboard.accountStatus(access.user(p),id,data);
    }
    @GetMapping("/companies") @Transactional(readOnly=true)
    List<Map<String,Object>> companies() {
        return jobs.allCompanies().stream().map(jobs::companyView).toList();
    }
    @PatchMapping("/companies/{id}/{action}")
    Map<String,Object> company(Principal p,@PathVariable long id,@PathVariable String action,@RequestBody Map<String,Object> data) {
        return jobs.companyAction(access.user(p),id,action,data);
    }
    @GetMapping("/jobs") @Transactional(readOnly=true)
    List<Map<String,Object>> jobs() {
        return jobs.allJobs().stream().map(jobs::jobView).toList();
    }
    @PatchMapping("/jobs/{id}/{action}")
    Map<String,Object> job(Principal p,@PathVariable long id,@PathVariable String action,@RequestBody Map<String,Object> data) {
        return jobs.jobAction(access.user(p),id,action,data);
    }
    @GetMapping("/reports")
    Map<String,Object> reports(Principal p) { return dashboard.report(access.user(p)); }
    @GetMapping("/audit")
    Map<String,Object> audit(@RequestParam(defaultValue="0") int page) { return dashboard.audits(page); }
    @GetMapping("/flags")
    List<Map<String,Object>> flags() { return dashboard.flags(); }
    @PatchMapping("/flags/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void resolve(Principal p,@PathVariable long id,@RequestBody Map<String,Object> data) {
        dashboard.resolve(access.user(p),id,data);
    }
}
