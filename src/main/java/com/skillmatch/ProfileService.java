package com.skillmatch;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.skillmatch.ApiErrors.*;
import static com.skillmatch.Values.*;

@Service
class ProfileService {
    private final Profiles profiles;
    private final Accounts accounts;
    ProfileService(Profiles profiles,Accounts accounts) {
        this.profiles=profiles;
        this.accounts=accounts;
    }

    Profile get(Account user) { return profiles.findByOwnerId(user.id).orElseThrow(ApiErrors::absent); }

    Map<String,Object> profile(Account user) { return profileView(get(user)); }

    @Transactional
    Map<String,Object> update(Account user,Map<String,Object> input) {
        Account locked=accounts.lock(user.id).orElseThrow(ApiErrors::absent);
        Profile p=get(locked);
        Map<String,Object> result=view();
        for(String key:List.of("phone","city","state","address","qualificationPreference","locationPreference"))
            result.put(key,text(input,key,200,false));
        for(String key:List.of("linkedin","github","leetcode")) result.put(key,url(input,key));
        result.put("education",section(input,"education",List.of("qualification","college"),List.of("university","branch","year","grade")));
        result.put("experience",section(input,"experience",List.of("company","position"),List.of("start","end","description","kind")));
        result.put("internships",section(input,"internships",List.of("company","position"),List.of("start","end","description")));
        result.put("certifications",section(input,"certifications",List.of("title","issuer"),List.of("year","description")));
        var skills=new ArrayList<Map<String,Object>>();
        Set<String> names=new HashSet<>();
        for(var row:rows(input,"skills")) {
            String name=text(row,"name",100,true);
            if(!names.add(normalize(name))) throw bad("Each skill can only appear once.");
            skills.add(view("name",name,"type",choice(row,"type","TECHNICAL","SOFT"),
                "proficiency",choice(row,"proficiency","BEGINNER","INTERMEDIATE","ADVANCED"),
                "evidence",text(row,"evidence",500,false),"verified",false));
        }
        result.put("skills",skills);
        var projects=new ArrayList<Map<String,Object>>();
        Set<Long> existingProjects=new HashSet<>();
        for(var row:rows(details(p.details),"projects")) {
            if(row.get("id") instanceof Number number) existingProjects.add(number.longValue());
        }
        for(var row:rows(input,"projects")) {
            long projectId;
            if(row.get("id")==null || row.get("id").toString().isBlank()) {
                projectId=java.util.concurrent.ThreadLocalRandom.current().nextLong(1,1L<<52);
            } else {
                projectId=id(row,"id");
                if(!existingProjects.remove(projectId)) throw bad("An unknown or duplicate project ID was supplied.");
            }
            projects.add(view("id",projectId,"title",text(row,"title",150,true),"description",
                text(row,"description",3000,true),"technologies",text(row,"technologies",500,false),
                "contribution",text(row,"contribution",3000,false),"link",url(row,"link")));
        }
        result.put("projects",projects);
        result.put("years",number(input,"years",0,70));
        result.put("careerStage",choice(input,"careerStage","FRESHER","EXPERIENCED"));
        String name=text(input,"name",120,true);
        locked.name=name;
        p.details=json(result);
        if(!ready(p)) p.active=false;
        return profileView(p);
    }

    @Transactional
    Map<String,Object> activate(Account user,boolean active) {
        accounts.lock(user.id).orElseThrow(ApiErrors::absent);
        Profile profile=get(user);
        if (active && !ready(profile))
            throw bad("Complete "+String.join(", ",checklist(profile).entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).toList())+".");
        profile.active=active;
        profile.deactivated=!active;
        return profileView(profile);
    }

    Map<String,Object> profileView(Profile p) {
        String state=p.active && ready(p)?"ACTIVE":p.deactivated?"DEACTIVATED":ready(p)?"READY_TO_ACTIVATE":"PROFILE_INCOMPLETE";
        return view("account",AuthService.accountView(p.owner),"details",details(p.details),"checklist",checklist(p),"state",state,"resumeId",p.resumeId);
    }

    boolean ready(Profile p) { return checklist(p).values().stream().allMatch(Boolean::booleanValue); }

    private Map<String,Boolean> checklist(Profile p) {
        var data=details(p.details);
        Map<String,Boolean> checks=new LinkedHashMap<>();
        checks.put("Verified email",p.owner.verified);
        checks.put("Phone, city and state",data.get("phone")!=null && data.get("city")!=null && data.get("state")!=null);
        checks.put("Education",!rows(data,"education").isEmpty());
        checks.put("Technical skill",rows(data,"skills").stream().anyMatch(s -> "TECHNICAL".equals(s.get("type"))));
        checks.put("Resume",p.resumeId!=null);
        return checks;
    }

    private List<Map<String,Object>> section(Map<String,Object> input,String key,List<String> required,List<String> optional) {
        var result=new ArrayList<Map<String,Object>>();
        for(var row:rows(input,key)) {
            var item=view();
            required.forEach(field -> item.put(field,text(row,field,200,true)));
            optional.forEach(field -> item.put(field,text(row,field,field.equals("description")?3000:200,false)));
            result.add(item);
        }
        return result;
    }

    static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+"," "); }
}
