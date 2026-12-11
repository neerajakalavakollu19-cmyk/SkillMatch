package com.skillmatch;

import java.time.*;
import java.util.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.skillmatch.ApiErrors.*;
import static com.skillmatch.Values.*;

@Service
@Transactional(readOnly=true)
class RecruitmentService {
    private static final Map<String,List<String>> NEXT=Map.of(
        "APPLIED",List.of("UNDER_REVIEW","SHORTLISTED","REJECTED"),
        "UNDER_REVIEW",List.of("SHORTLISTED","REJECTED"),
        "SHORTLISTED",List.of("INTERVIEW_SCHEDULED","SELECTED","REJECTED"),
        "INTERVIEW_SCHEDULED",List.of("SHORTLISTED","INTERVIEW_COMPLETED","REJECTED"),
        "INTERVIEW_COMPLETED",List.of("INTERVIEW_SCHEDULED","SELECTED","REJECTED"));
    final Submissions submissions;
    final Histories histories;
    final Interviews interviews;
    final Accounts accounts;
    final JobService jobs;
    final ProfileService profiles;
    final Matching matching;
    final Activity activity;
    final Files files;

    RecruitmentService(Submissions submissions,Histories histories,Interviews interviews,Accounts accounts,JobService jobs,
                       ProfileService profiles,Matching matching,Activity activity,Files files) {
        this.submissions=submissions;
        this.histories=histories;
        this.interviews=interviews;
        this.accounts=accounts;
        this.jobs=jobs;
        this.profiles=profiles;
        this.matching=matching;
        this.activity=activity;
        this.files=files;
    }

    @Transactional
    Map<String,Object> apply(Account user,long jobId) {
        Access.role(user,Role.CANDIDATE);
        Account locked=accounts.lock(user.id).orElseThrow(ApiErrors::absent);
        Profile profile=profiles.get(locked);
        if(!locked.enabled || !profile.active || !profiles.ready(profile)) throw forbidden("Activate your candidate profile before applying.");
        Job job=jobs.lockForApplication(jobId);
        if(!JobService.open(job)) throw conflict("This job is no longer accepting applications.");
        if(submissions.existsByCandidateIdAndJobId(user.id,jobId)) throw conflict("You have already applied for this job.");
        Submission application=new Submission();
        application.candidate=locked;
        application.job=job;
        submissions.save(application);
        history(application,user,null,"APPLIED",null);
        activity.notify(job.owner,"New application for "+job.title);
        activity.notify(user,"Application received for "+job.title);
        return applicationView(application);
    }

    List<Submission> visible(Account user) {
        return switch(user.role) {
            case CANDIDATE -> submissions.findByCandidateIdOrderByIdDesc(user.id);
            case RECRUITER -> submissions.findByJobOwnerIdOrderByIdDesc(user.id);
            case ADMIN -> submissions.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC,"id"));
        };
    }

    Map<String,Object> list(Account user,String status,Long jobId,int page) {
        if(page<0 || page>100000) throw bad("Invalid page.");
        var found=submissions.search(user.role==Role.CANDIDATE?user.id:null,user.role==Role.RECRUITER?user.id:null,
            jobId,status==null || status.isBlank()?null:status,PageRequest.of(page,20,Sort.by(Sort.Direction.DESC,"id")));
        return view("items",found.map(this::applicationView).getContent(),"page",page,
            "pages",found.getTotalPages(),"total",found.getTotalElements());
    }

    Submission get(Account user,long id) {
        Submission app=submissions.findById(id).orElseThrow(ApiErrors::absent);
        if(user.role==Role.CANDIDATE) Access.owner(user,app.candidate);
        if(user.role==Role.RECRUITER) Access.owner(user,app.job.owner);
        return app;
    }

    Map<String,Object> detail(Account user,long id) {
        Submission app=get(user,id);
        Map<String,Object> result=applicationView(app);
        result.put("history",histories.findByApplicationIdOrderByIdAsc(id).stream().map(h ->
            view("from",h.previousStatus,"to",h.newStatus,"actor",h.actor.name,"created",h.created,
                "reason",user.role==Role.CANDIDATE?null:h.reason)).toList());
        if(user.role!=Role.ADMIN)
            result.put("interviews",interviews.findByApplicationIdOrderByIdDesc(id).stream().map(i -> interviewView(user,i)).toList());
        if(user.role==Role.RECRUITER) {
            Profile profile=profiles.get(app.candidate);
            result.put("profile",profiles.profileView(profile));
            result.put("portfolioFiles",files.findByOwnerIdAndPurposeOrderByIdDesc(app.candidate.id,"project").stream()
                .map(f -> view("id",f.id,"subject",f.subject,"name",f.originalName,"type",f.contentType)).toList());
            if(profile.resumeId!=null) files.findById(profile.resumeId).ifPresent(f ->
                result.put("resume",view("id",f.id,"name",f.originalName,"type",f.contentType)));
            files.findByOwnerIdAndPurposeOrderByIdDesc(app.candidate.id,"photo").stream().findFirst().ifPresent(f ->
                result.put("photo",view("id",f.id,"name",f.originalName,"type",f.contentType)));
            result.put("match",matching.score(profile,app.job));
            result.put("transitions",NEXT.getOrDefault(app.status,List.of()).stream().filter(s ->
                !Set.of("INTERVIEW_SCHEDULED","INTERVIEW_COMPLETED","SHORTLISTED").contains(s)
                || (s.equals("SHORTLISTED") && !app.status.equals("INTERVIEW_SCHEDULED"))).toList());
        }
        return result;
    }

    @Transactional
    Map<String,Object> change(Account user,long id,Map<String,Object> input) {
        Access.role(user,Role.RECRUITER);
        Submission app=get(user,id);
        String status=text(input,"status",60,true);
        if(Set.of("INTERVIEW_SCHEDULED","INTERVIEW_COMPLETED").contains(status) ||
            (app.status.equals("INTERVIEW_SCHEDULED") && status.equals("SHORTLISTED"))) throw bad("Use the interview workflow.");
        String reason=text(input,"reason",250,false);
        transition(app,user,status,reason);
        if(status.equals("REJECTED")) interviews.findByApplicationIdOrderByIdDesc(id).stream().filter(i -> i.status.equals("SCHEDULED"))
            .forEach(i -> { i.status="CANCELLED"; i.reason="Application closed"; });
        return applicationView(app);
    }

    @Transactional
    Map<String,Object> manageInterview(Account user,long appId,Long interviewId,String action,Map<String,Object> input) {
        Access.role(user,Role.RECRUITER);
        Submission app=get(user,appId);
        Interview i=interviewId==null?new Interview():interviews.findById(interviewId).orElseThrow(ApiErrors::absent);
        if(interviewId!=null && !i.application.id.equals(appId)) throw absent();
        if(action.equals("feedback")) {
            if(!i.status.equals("COMPLETED")) throw conflict("Complete the interview before recording feedback.");
            i.feedback=text(input,"feedback",4000,true);
        } else if(action.equals("schedule") || action.equals("reschedule")) {
            if(action.equals("schedule")) {
                if(interviewId!=null) throw bad("Use reschedule for existing interviews.");
                transition(app,user,"INTERVIEW_SCHEDULED",null);
                i.application=app;
            } else {
                requireScheduled(i);
                i.reason=text(input,"reason",250,true);
            }
            i.zone=text(input,"zone",80,true);
            LocalDateTime time=LocalDateTime.parse(text(input,"time",32,true));
            var offsets=ZoneId.of(i.zone).getRules().getValidOffsets(time);
            if(offsets.size()!=1) throw bad("Choose an unambiguous time in this time zone.");
            i.starts=time.toInstant(offsets.getFirst());
            if(!i.starts.isAfter(Instant.now())) throw bad("Choose an interview time in the future.");
            i.mode=choice(input,"mode","VIRTUAL","IN_PERSON","PHONE");
            i.venue=i.mode.equals("VIRTUAL")?url(input,"venue"):text(input,"venue",500,true);
            if(i.venue==null) throw bad("Provide a meeting link or venue.");
            i.instructions=text(input,"instructions",4000,false);
            i.reminded=false;
        } else {
            requireScheduled(i);
            switch(action) {
                case "cancel" -> {
                    i.reason=text(input,"reason",250,true);
                    i.status="CANCELLED";
                    transition(app,user,"SHORTLISTED",i.reason);
                }
                case "complete" -> {
                    if(i.starts.isAfter(Instant.now())) throw conflict("The interview has not started.");
                    i.status="COMPLETED";
                    i.feedback=text(input,"feedback",4000,false);
                    transition(app,user,"INTERVIEW_COMPLETED",null);
                }
                default -> throw bad("Unknown interview action.");
            }
        }
        interviews.save(i);
        activity.log(user,"INTERVIEW_"+action.toUpperCase(Locale.ROOT),"Interview",i.id,i.reason);
        if(!action.equals("feedback")) activity.notify(app.candidate,"Interview "+action+" · "+app.job.title);
        return interviewView(user,i);
    }

    List<Map<String,Object>> interviewList(Account user) {
        return visible(user).stream().flatMap(a -> interviews.findByApplicationIdOrderByIdDesc(a.id).stream())
            .sorted(Comparator.comparing(i -> i.starts)).map(i -> interviewView(user,i)).toList();
    }

    @Scheduled(fixedDelay=60000)
    @Transactional
    public void remind() {
        Instant now=Instant.now();
        for(Interview i:interviews.findByStatusAndRemindedFalseAndStartsBetween("SCHEDULED",now,now.plus(Duration.ofHours(24)))) {
            activity.notify(i.application.candidate,"Interview within 24 hours · "+i.application.job.title);
            i.reminded=true;
        }
    }

    private void requireScheduled(Interview interview) {
        if(interview.id==null || !interview.status.equals("SCHEDULED")) throw conflict("This interview is not scheduled.");
    }

    private void transition(Submission app,Account user,String status,String reason) {
        if(!NEXT.getOrDefault(app.status,List.of()).contains(status)) throw conflict("This application cannot move to "+status+".");
        history(app,user,app.status,status,reason);
        app.status=status;
        activity.notify(app.candidate,"Application update for "+app.job.title+" · "+status.replace('_',' ').toLowerCase(Locale.ROOT));
    }

    private void history(Submission app,Account user,String oldStatus,String newStatus,String reason) {
        History h=new History();
        h.application=app;
        h.actor=user;
        h.previousStatus=oldStatus;
        h.newStatus=newStatus;
        h.reason=reason;
        histories.save(h);
        activity.log(user,"APPLICATION_"+newStatus,"Application",app.id,reason);
    }

    Map<String,Object> applicationView(Submission a) {
        var result=view("id",a.id,"jobId",a.job.id,"title",a.job.title,"company",a.job.company.name,"candidate",a.candidate.name,
            "status",a.status,"created",a.created);
        return result;
    }

    private Map<String,Object> interviewView(Account user,Interview i) {
        return view("id",i.id,"applicationId",i.application.id,"title",i.application.job.title,"candidate",i.application.candidate.name,
            "starts",i.starts,"zone",i.zone,"mode",i.mode,"venue",i.venue,"instructions",i.instructions,"status",i.status,"reason",i.reason,
            "feedback",user.role==Role.RECRUITER?i.feedback:null);
    }
}
