package com.skillmatch;

import java.net.URI;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.core.type.TypeReference;
import static com.skillmatch.ApiErrors.*;

final class Values {
    private static final ObjectMapper JSON = new ObjectMapper();
    static Map<String,Object> view(Object... entries) {
        Map<String,Object> result = new LinkedHashMap<>();
        for (int i=0;i<entries.length;i+=2) result.put((String)entries[i],entries[i+1]);
        return result;
    }
    static String text(Map<String,?> data,String key,int max,boolean required) {
        Object raw = data.get(key);
        if (raw == null && !required) return null;
        if (!(raw instanceof String value) || value.strip().length()>max || (required && value.isBlank()))
            throw bad(key + " is required or has an invalid length.");
        return value.isBlank() ? null : value.strip();
    }
    static String url(Map<String,?> data,String key) {
        String value = text(data,key,500,false);
        if(value == null) return null;
        URI uri = URI.create(value);
        if (!Set.of("https","http").contains(Objects.toString(uri.getScheme(),"")) || uri.getHost()==null || uri.getUserInfo()!=null)
            throw bad(key + " must be an HTTP or HTTPS link.");
        return value;
    }
    static int number(Map<String,?> data,String key,int min,int max) {
        try {
            int value = Integer.parseInt(String.valueOf(data.get(key)));
            if(value >= min && value <= max) return value;
        } catch(NumberFormatException ignored) {}
        throw bad(key+" must be a whole number from "+min+" to "+max+".");
    }
    static long id(Map<String,?> data,String key) {
        try {
            long value = Long.parseLong(String.valueOf(data.get(key)));
            if (value>0) return value;
        } catch(NumberFormatException ignored) {}
        throw bad(key+" must be a valid identifier.");
    }
    static String choice(Map<String,?> data,String key,String... options) {
        String value = text(data,key,60,true);
        if(!List.of(options).contains(value)) throw bad("Invalid "+key+".");
        return value;
    }
    static String json(Map<String,?> data) {
        try { return JSON.writeValueAsString(data); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
    static Map<String,Object> details(String data) {
        try { return JSON.readValue(data,new TypeReference<LinkedHashMap<String,Object>>(){}); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
    @SuppressWarnings("unchecked")
    static List<Map<String,Object>> rows(Map<String,?> data,String key) {
        Object raw = data.get(key);
        if (raw==null) return List.of();
        if (!(raw instanceof List<?> list) || list.size()>50 || list.stream().anyMatch(e -> !(e instanceof Map)))
            throw bad(key+" must be a list of up to 50 records.");
        return (List<Map<String,Object>>) raw;
    }
}
