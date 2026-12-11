package com.skillmatch;

import java.time.*;
import java.util.*;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.skillmatch.ApiErrors.*;
import static com.skillmatch.Values.*;

@Service
@Transactional(readOnly=true)
class JobService {
    final Jobs jobs;
    final Companies companies;
    final SavedJobs saved;
    final Activity activity;
    final Accounts accounts;

    JobService(Jobs jobs,Companies companies,SavedJobs saved,Activity activity,Accounts accounts) {
        this.jobs=jobs;
        this.companies=companies;
        this.saved=saved;
        this.activity=activity;
        this.accounts=accounts;
    }

    Job job(long id) { return jobs.findById(id).orElseThrow(ApiErrors::absent); }
    @Transactional
    Job lockForApplication(long id) { return jobs.lockForApplication(id).orElseThrow(ApiErrors::absent); }

    List<Job> allJobs() { return jobs.findAll(Sort.by(Sort.Direction.DESC,"id")); }

    List<Company> allCompanies() { return companies.findAll(Sort.by(Sort.Direction.DESC,"id")); }

    Company company(long id) { return companies.findById(id).orElseThrow(ApiErrors::absent); }
    static LocalDate today() { return LocalDate.now(ZoneOffset.UTC); }

    static boolean open(Job j) {
        return j.status.equals("OPEN") && !j.deadline.isBefore(today()) && j.company.status.equals("VERIFIED") && j.owner.enabled;
    }

    Map<String,Object> browse(Map<String,String> filters, int page) {
        if(page<0 || page>100000) throw bad("Invalid page.");
        var found=jobs.findAll((root,query,cb) -> {
            List<Predicate> terms=new ArrayList<>();
            terms.add(cb.equal(root.get("status"),"OPEN"));
            terms.add(cb.greaterThanOrEqualTo(root.get("deadline"),today()));
            terms.add(cb.equal(root.get("company").get("status"),"VERIFIED"));
            terms.add(cb.isTrue(root.get("owner").get("enabled")));
            for(String field:List.of("title","location","employment","skill")) {
                String value=text(filters,field,150,false);
                if(value==null) continue;
                String pattern="%"+value.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
                terms.add(cb.like(cb.lower(root.get(field.equals("skill")?"skillSearch":field)),pattern,'!'));
            }
            for(String key:List.of("experience","salaryMin","salaryMax")) {
                if(text(filters,key,12,false)==null) continue;
                int value=number(filters,key,0,Integer.MAX_VALUE);
                switch(key) {
                    case "experience" -> {
                        terms.add(cb.le(root.get("experienceMin"),value));
                        terms.add(cb.ge(root.get("experienceMax"),value));
                    }
                    case "salaryMin" -> terms.add(cb.ge(root.get("salaryMax"),value));
                    case "salaryMax" -> terms.add(cb.le(root.get("salaryMin"),value));
                }
            }
            return cb.and(terms.toArray(Predicate[]::new));
        },PageRequest.of(page,12,Sort.by(Sort.Direction.DESC,"id")));
        return view("items",found.map(this::jobView).getContent(),"page",page,"pages",found.getTotalPages(),"total",found.getTotalElements());
    }

    Map<String,Object> detail(Account user,long id) {
        Job job=job(id);
        if (user.role==Role.CANDIDATE && !open(job) && saved.findByOwnerIdAndJobId(user.id,id).isEmpty())
            throw absent();
        if(user.role==Role.RECRUITER) Access.owner(user,job.owner);
        return jobView(job);
    }

    List<Map<String,Object>> ownJobs(Account user) { return jobs.findByOwnerIdOrderByIdDesc(user.id).stream().map(this::jobView).toList(); }
    List<Map<String,Object>> ownCompanies(Account user) { return companies.findByOwnerIdOrderByIdDesc(user.id).stream().map(this::companyView).toList(); }
    List<Map<String,Object>> saved(Account user) { return saved.findByOwnerIdOrderByIdDesc(user.id).stream().map(s -> jobView(s.job)).toList(); }

    @Transactional
    void save(Account user,long id,boolean add) {
        accounts.lock(user.id).orElseThrow(ApiErrors::absent);
        var existing=saved.findByOwnerIdAndJobId(user.id,id);
        if (!add) { existing.ifPresent(saved::delete); return; }
        Job job=job(id);
        if (!open(job)) throw absent();
        if (existing.isEmpty()) {
            SavedJob row=new SavedJob();
            row.owner=user;
            row.job=job;
            saved.save(row);
        }
    }

    @Transactional
    Map<String,Object> editCompany(Account user,Long id,Map<String,Object> input) {
        Company company=id==null?new Company():company(id);
        if(id==null) company.owner=user;
        Access.owner(user,company.owner);
        company.name=text(input,"name",180,true);
        company.details=json(view("industry",text(input,"industry",150,true),"location",text(input,"location",180,true),
            "description",text(input,"description",4000,true),"website",url(input,"website"),"logo",url(input,"logo"),
            "phone",text(input,"phone",80,true),"designation",text(input,"designation",150,true),
            "linkedin",url(input,"linkedin"),"github",url(input,"github"),"evidence",text(input,"evidence",3000,false)));
        company.status="DRAFT";
        company.reason=null;
        company=companies.save(company);
        activity.log(user,"COMPANY_EDITED","Company",company.id,null);
        return companyView(company);
    }

    @Transactional
    Map<String,Object> companyAction(Account user,long id,String action,Map<String,Object> input) {
        Company company=company(id);
        String prior=company.status;
        if(action.equals("submit")) {
            Access.role(user,Role.RECRUITER);
            Access.owner(user,company.owner);
            Access.verified(user);
            if(!prior.equals("DRAFT") && !prior.equals("REJECTED")) throw conflict("This company cannot be submitted in its current state.");
            if(details(company.details).get("evidence")==null) throw bad("Provide supporting verification details.");
            company.status="PENDING";
            company.reason=null;
        } else {
            Access.role(user,Role.ADMIN);
            if(!prior.equals("PENDING")) throw conflict("Only a pending company can be reviewed.");
            company.status=switch(action) { case "verify" -> "VERIFIED"; case "reject" -> "REJECTED"; default -> throw bad("Unknown review action."); };
            company.reason=text(input,"reason",250,action.equals("reject"));
            company.reviewer=user;
            company.reviewed=Instant.now();
            activity.notify(company.owner,"Company "+company.name+" · "+company.status);
        }
        activity.log(user,"COMPANY_"+company.status,"Company",id,company.reason);
        return companyView(company);
    }

    @Transactional
    Map<String,Object> editJob(Account user,Long id,Map<String,Object> input) {
        Job j=id==null?new Job():job(id);
        if(id==null) j.owner=user;
        Access.owner(user,j.owner);
        if(!Set.of("DRAFT","REJECTED").contains(j.status)) throw conflict("Only draft or rejected jobs can be edited.");
        j.company=company(id(input,"companyId"));
        Access.owner(user,j.company.owner);
        j.title=text(input,"title",200,true);
        j.location=text(input,"location",200,true);
        j.employment=choice(input,"employment","FULL_TIME","PART_TIME","CONTRACT","INTERNSHIP");
        j.deadline=LocalDate.parse(text(input,"deadline",10,true));
        if(j.deadline.isBefore(today())) throw bad("Choose a deadline today or later.");
        j.experienceMin=number(input,"experienceMin",0,70);
        j.experienceMax=number(input,"experienceMax",j.experienceMin,70);
        j.salaryMin=number(input,"salaryMin",0,100000000);
        j.salaryMax=number(input,"salaryMax",j.salaryMin,100000000);
        j.vacancies=number(input,"vacancies",1,100000);
        List<String> skills=Arrays.stream(text(input,"skills",2000,true).split(",")).map(String::strip)
            .filter(s -> !s.isEmpty()).distinct().toList();
        if(skills.isEmpty() || skills.size()>40) throw bad("Provide between 1 and 40 skills.");
        j.skillSearch=String.join(", ",skills);
        j.details=json(view("skills",skills,"description",text(input,"description",6000,true),
            "responsibilities",text(input,"responsibilities",6000,true),"education",text(input,"education",200,false)));
        j.status="DRAFT";
        j.updated=Instant.now();
        j.reason=null;
        j=jobs.save(j);
        activity.log(user,"JOB_EDITED","Job",j.id,null);
        return jobView(j);
    }

    @Transactional
    Map<String,Object> jobAction(Account user,long id,String action,Map<String,Object> input) {
        Job j=job(id);
        if(user.role==Role.RECRUITER) Access.owner(user,j.owner);
        String previous=j.status;
        String next=switch(action) {
            case "submit" -> {
                Access.role(user,Role.RECRUITER);
                Access.verified(user);
                if(!Set.of("DRAFT","REJECTED").contains(previous)) throw conflict("Only draft or rejected jobs can be submitted.");
                requirePublishable(j);
                yield "PENDING";
            }
            case "approve","reject" -> {
                Access.role(user,Role.ADMIN);
                if(!previous.equals("PENDING")) throw conflict("Only pending jobs can be reviewed.");
                yield action.equals("approve")?"APPROVED":"REJECTED";
            }
            case "publish" -> {
                Access.role(user,Role.RECRUITER);
                Access.verified(user);
                if(!Set.of("APPROVED","PAUSED").contains(previous)) throw conflict("This job has not been approved for publication.");
                requirePublishable(j);
                yield "OPEN";
            }
            case "deactivate" -> {
                if(!Set.of(Role.RECRUITER,Role.ADMIN).contains(user.role)) throw forbidden("Moderation access required.");
                if(!Set.of("OPEN","APPROVED","PAUSED").contains(previous)) throw conflict("This job cannot be deactivated.");
                yield user.role==Role.ADMIN?"REJECTED":"PAUSED";
            }
            case "close" -> {
                Access.role(user,Role.RECRUITER);
                if(!Set.of("OPEN","PAUSED","APPROVED").contains(previous)) throw conflict("This job cannot be closed.");
                yield "CLOSED";
            }
            default -> throw bad("Unknown job action.");
        };
        j.status=next;
        j.reason=text(input,"reason",250,action.equals("reject") || (user.role==Role.ADMIN && action.equals("deactivate")));
        j.updated=Instant.now();
        activity.log(user,"JOB_"+previous+"_TO_"+next,"Job",id,j.reason);
        if(user.role==Role.ADMIN) activity.notify(j.owner,"Job "+j.title+" · "+next);
        return jobView(j);
    }

    private void requirePublishable(Job j) {
        if(!j.company.status.equals("VERIFIED")) throw forbidden("A verified company is required to submit or publish jobs.");
        if(j.deadline.isBefore(today())) throw conflict("The deadline has passed.");
    }

    Map<String,Object> jobView(Job j) {
        return view("id",j.id,"title",j.title,"company",j.company.name,"companyId",j.company.id,"location",j.location,
            "employment",j.employment,"deadline",j.deadline,"status",j.status.equals("OPEN") && j.deadline.isBefore(today())?"EXPIRED":j.status,
            "experienceMin",j.experienceMin,"experienceMax",j.experienceMax,"salaryMin",j.salaryMin,"salaryMax",j.salaryMax,
            "vacancies",j.vacancies,"details",details(j.details),"reason",j.reason,"open",open(j),"created",j.created,"updated",j.updated);
    }

    Map<String,Object> companyView(Company c) {
        return view("id",c.id,"name",c.name,"owner",c.owner.name,"ownerId",c.owner.id,"details",details(c.details),
            "status",c.status,"reason",c.reason,"reviewed",c.reviewed,"reviewer",c.reviewer==null?null:c.reviewer.name);
    }
}
