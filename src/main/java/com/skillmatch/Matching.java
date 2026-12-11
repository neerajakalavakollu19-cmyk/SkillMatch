package com.skillmatch;

import java.util.*;
import org.springframework.stereotype.Service;
import static com.skillmatch.Values.*;

@Service
class Matching {
    Map<String,Object> score(Profile candidate,Job job) {
        var profile=details(candidate.details);
        var posting=details(job.details);
        Set<String> skills=new HashSet<>();
        rows(profile,"skills").forEach(row -> skills.add(ProfileService.normalize(row.get("name").toString())));
        Map<String,String> requirements=new LinkedHashMap<>();
        for(Object skill:(List<?>)posting.get("skills")) requirements.putIfAbsent(ProfileService.normalize(skill.toString()),skill.toString());
        List<String> matched=new ArrayList<>(), missing=new ArrayList<>();
        requirements.forEach((key,value) -> (skills.contains(key)?matched:missing).add(value));
        int coverage=requirements.isEmpty()?100:(int)Math.round(100.0*matched.size()/requirements.size());
        int years=((Number)profile.getOrDefault("years",0)).intValue();
        String education=Objects.toString(posting.get("education"),"");
        boolean educationMatch=education.isBlank() || rows(profile,"education").stream().anyMatch(row ->
            ProfileService.normalize(row.get("qualification").toString()).equals(ProfileService.normalize(education)));
        String preference=Objects.toString(profile.get("locationPreference"),"");
        boolean locationMatch=preference.isBlank() || ProfileService.normalize(preference).equals(ProfileService.normalize(job.location));
        int skillPoints=(int)Math.round(0.7*coverage);
        int experiencePoints=years>=job.experienceMin?15:0;
        int educationPoints=educationMatch?10:0;
        int locationPoints=locationMatch?5:0;
        return view("score",coverage,"matched",matched,"missing",missing,"evidence","Self-declared",
            "suggestions",missing.stream().map(s -> "Practice "+s+" and document it in a portfolio project.").toList(),
            "evaluation",skillPoints+experiencePoints+educationPoints+locationPoints,
            "components",view("Required skills (70)",skillPoints,"Experience (15)",experiencePoints,
                "Education (10)",educationPoints,"Location preference (5)",locationPoints));
    }
}
