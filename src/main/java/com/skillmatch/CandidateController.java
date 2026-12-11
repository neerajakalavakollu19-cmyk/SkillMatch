package com.skillmatch;

import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/candidates")
class CandidateController {
    final Access access;
    final ProfileService profiles;
    final JobService jobs;
    final Matching matching;
    final DashboardService dashboard;

    CandidateController(Access access,ProfileService profiles,JobService jobs,Matching matching,DashboardService dashboard) {
        this.access=access;
        this.profiles=profiles;
        this.jobs=jobs;
        this.matching=matching;
        this.dashboard=dashboard;
    }
    @GetMapping("/profile")
    Map<String,Object> get(Principal p) { return profiles.profile(access.user(p)); }
    @PutMapping("/profile")
    Map<String,Object> edit(Principal p,@RequestBody Map<String,Object> body) { return profiles.update(access.user(p),body); }
    @PostMapping("/activate")
    Map<String,Object> activate(Principal p) { return profiles.activate(access.user(p),true); }
    @PostMapping("/deactivate")
    Map<String,Object> deactivate(Principal p) { return profiles.activate(access.user(p),false); }
    @GetMapping("/saved")
    List<Map<String,Object>> saved(Principal p) { return jobs.saved(access.user(p)); }
    @PutMapping("/saved/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(Principal p,@PathVariable long id) { jobs.save(access.user(p),id,true); }
    @DeleteMapping("/saved/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void unsave(Principal p,@PathVariable long id) { jobs.save(access.user(p),id,false); }
    @GetMapping("/match/{id}") @Transactional(readOnly=true)
    Map<String,Object> match(Principal p,@PathVariable long id) {
        Account user=access.user(p);
        jobs.detail(user,id);
        return matching.score(profiles.get(user),jobs.job(id));
    }
    @PostMapping("/report/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(Principal p,@PathVariable long id,@RequestBody Map<String,Object> body) { dashboard.flag(access.user(p),id,body); }
}
