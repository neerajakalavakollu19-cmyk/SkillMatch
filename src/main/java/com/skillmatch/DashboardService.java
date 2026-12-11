package com.skillmatch;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.skillmatch.ApiErrors.*;
import static com.skillmatch.Values.*;

@Service
@Transactional(readOnly=true)
class DashboardService {
    final Accounts accounts;
    final Profiles profiles;
    final JobService jobs;
    final RecruitmentService recruitment;
    final Activity activity;
    final ContentReports reports;

    DashboardService(Accounts accounts,Profiles profiles,JobService jobs,RecruitmentService recruitment,Activity activity,ContentReports reports) {
        this.accounts=accounts;
        this.profiles=profiles;
        this.jobs=jobs;
        this.recruitment=recruitment;
        this.activity=activity;
        this.reports=reports;
    }

    Map<String,Object> dashboard(Account user) {
        var apps=recruitment.visible(user);
        Map<String,Long> statuses=apps.stream().collect(Collectors.groupingBy(a -> a.status,TreeMap::new,Collectors.counting()));
        Map<String,Object> metrics=view();
        var interviews=recruitment.interviewList(user);
        long upcoming=interviews.stream().filter(i -> "SCHEDULED".equals(i.get("status")) && ((Instant)i.get("starts")).isAfter(Instant.now())).count();
        switch(user.role) {
            case CANDIDATE -> metrics.putAll(view("Applications",apps.size(),"Saved jobs",jobs.saved(user).size(),
                "Upcoming interviews",upcoming,"Unread notifications",activity.notices.findByOwnerIdOrderByIdDesc(user.id).stream().filter(n -> !n.seen).count()));
            case RECRUITER -> metrics.putAll(view("Active jobs",jobs.ownJobs(user).stream().filter(j -> Boolean.TRUE.equals(j.get("open"))).count(),
                "Applicants",apps.size(),"Shortlisted",statuses.getOrDefault("SHORTLISTED",0L),"Rejected",statuses.getOrDefault("REJECTED",0L),
                "Upcoming interviews",upcoming,"Completed interviews",interviews.stream().filter(i -> "COMPLETED".equals(i.get("status"))).count()));
            case ADMIN -> {
                var users=accounts.findAll();
                var allJobs=jobs.allJobs();
                metrics.putAll(view("Candidates",users.stream().filter(a -> a.role==Role.CANDIDATE).count(),
                    "Active candidates",profiles.findAll().stream().filter(p -> p.active && p.owner.enabled && p.owner.verified).count(),
                    "Recruiters",users.stream().filter(a -> a.role==Role.RECRUITER).count(),
                    "Verified companies",jobs.allCompanies().stream().filter(c -> c.status.equals("VERIFIED")).count(),
                    "Jobs",allJobs.size(),"Pending job reviews",allJobs.stream().filter(j -> j.status.equals("PENDING")).count(),
                    "Applications",apps.size(),"Selected",statuses.getOrDefault("SELECTED",0L)));
            }
        }
        Map<String,Long> jobPerformance=apps.stream().collect(Collectors.groupingBy(a -> a.job.title+" #"+a.job.id,TreeMap::new,Collectors.counting()));
        return view("metrics",metrics,"statuses",statuses,"jobPerformance",jobPerformance,"recent",apps.stream().limit(5).map(recruitment::applicationView).toList(),
            "interviews",interviews.stream().filter(i -> "SCHEDULED".equals(i.get("status"))).limit(5).toList());
    }

    Map<String,Object> report(Account user) {
        var apps=recruitment.visible(user);
        var result=view("Applications per month",apps.stream().collect(Collectors.groupingBy(a -> month(a.created),TreeMap::new,Collectors.counting())),
            "Applications per job",apps.stream().collect(Collectors.groupingBy(a -> a.job.title+" #"+a.job.id,TreeMap::new,Collectors.counting())),
            "Hiring outcomes",apps.stream().collect(Collectors.groupingBy(a -> a.status,TreeMap::new,Collectors.counting())));
        if(user.role==Role.ADMIN) {
            var postings=jobs.allJobs();
            result.put("Registrations per month",accounts.findAll().stream().collect(Collectors.groupingBy(a -> month(a.created),TreeMap::new,Collectors.counting())));
            result.put("Jobs per employment type",postings.stream().collect(Collectors.groupingBy(j -> j.employment,TreeMap::new,Collectors.counting())));
            result.put("Required skills",postings.stream().flatMap(j -> ((List<?>)details(j.details).get("skills")).stream())
                .map(Object::toString).map(ProfileService::normalize).collect(Collectors.groupingBy(s -> s,TreeMap::new,Collectors.counting())));
        }
        return result;
    }

    private String month(Instant time) { return YearMonth.from(time.atOffset(ZoneOffset.UTC)).toString(); }

    Map<String,Object> accounts(Role role,String q,int page) {
        if(page<0 || page>100000) throw bad("Invalid page.");
        String pattern="%"+q.strip().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        var found=accounts.search(role,pattern,PageRequest.of(page,20,Sort.by(Sort.Direction.DESC,"id")));
        return view("items",found.map(AuthService::accountView).getContent(),"page",page,
            "pages",found.getTotalPages(),"total",found.getTotalElements());
    }

    @Transactional
    Map<String,Object> accountStatus(Account admin,long id,Map<String,Object> input) {
        Account account=accounts.lock(id).orElseThrow(ApiErrors::absent);
        if(account.role==Role.ADMIN) throw forbidden("Administrator accounts cannot be changed here.");
        account.enabled=choice(input,"status","ENABLE","DISABLE").equals("ENABLE");
        account.tokenVersion++;
        activity.log(admin,account.enabled?"ACCOUNT_ENABLED":"ACCOUNT_DISABLED","Account",id,text(input,"reason",250,true));
        return AuthService.accountView(account);
    }

    List<Map<String,Object>> notices(Account user) {
        return activity.notices.findByOwnerIdOrderByIdDesc(user.id).stream().map(n ->
            view("id",n.id,"message",n.message,"seen",n.seen,"created",n.created)).toList();
    }

    @Transactional
    void mark(Account user,long id) {
        Notice notice=activity.notices.findById(id).orElseThrow(ApiErrors::absent);
        Access.owner(user,notice.owner);
        notice.seen=true;
    }

    @Transactional
    void flag(Account user,long id,Map<String,Object> input) {
        Job j=jobs.job(id);
        if(!JobService.open(j)) throw absent();
        ContentReport report=new ContentReport();
        report.owner=user;
        report.job=j;
        report.reason=text(input,"reason",250,true);
        reports.save(report);
        activity.log(user,"JOB_REPORTED","Job",id,null);
    }

    List<Map<String,Object>> flags() {
        return reports.findAll(Sort.by(Sort.Direction.DESC,"id")).stream().map(r ->
            view("id",r.id,"title",r.job.title,"jobId",r.job.id,"reason",r.reason,"status",r.status,
                "resolution",r.resolution,"created",r.created)).toList();
    }

    @Transactional
    void resolve(Account admin,long id,Map<String,Object> input) {
        ContentReport report=reports.findById(id).orElseThrow(ApiErrors::absent);
        if(!report.status.equals("OPEN")) throw conflict("This report is already resolved.");
        report.resolution=text(input,"reason",250,true);
        report.status="RESOLVED";
        activity.log(admin,"REPORT_RESOLVED","Report",id,report.resolution);
        activity.notify(report.owner,"Report reviewed for "+report.job.title);
    }

    Map<String,Object> audits(int page) {
        if(page<0 || page>100000) throw bad("Invalid page.");
        var result=activity.audits.findAll(PageRequest.of(page,30,Sort.by(Sort.Direction.DESC,"id")));
        return view("page",page,"pages",result.getTotalPages(),"total",result.getTotalElements(),"items",result.map(a ->
            view("id",a.id,"actor",a.actor==null?"System":a.actor.name,"action",a.action,"type",a.subjectType,"subjectId",a.subjectId,
                "reason",a.reason,"created",a.created)).getContent());
    }
}
