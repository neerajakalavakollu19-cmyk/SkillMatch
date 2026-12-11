package com.skillmatch;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.stream.*;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import static com.skillmatch.ApiErrors.*;
import static com.skillmatch.Values.*;

@Service
class FileService {
    private final Files files;
    private final Accounts accounts;
    private final Submissions applications;
    private final ProfileService profiles;
    private final JobService jobs;
    private final Activity activity;
    private final Path root;
    private final Tika tika=new Tika();
    private static final String DOCX="application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    FileService(Files files,Accounts accounts,Submissions applications,ProfileService profiles,JobService jobs,Activity activity,
                @Value("${app.storage}") String storage) {
        this.files=files;
        this.accounts=accounts;
        this.applications=applications;
        this.profiles=profiles;
        this.jobs=jobs;
        this.activity=activity;
        this.root=Path.of(storage).toAbsolutePath().normalize();
    }

    @Transactional
    Map<String,Object> upload(Account owner,String purpose,Long subject,MultipartFile file) throws IOException {
        accounts.lock(owner.id).orElseThrow(ApiErrors::absent);
        Access.verified(owner);
        Profile profile=null;
        switch(purpose) {
            case "resume","photo","project" -> {
                Access.role(owner,Role.CANDIDATE);
                profile=profiles.get(owner);
                if(purpose.equals("project") && (subject==null || rows(details(profile.details),"projects").stream()
                    .noneMatch(row -> row.get("id") instanceof Number number && number.longValue()==subject)))
                    throw bad("Save and select a portfolio project before uploading an attachment.");
            }
            case "company" -> {
                if(subject==null) throw bad("Select a company.");
                var company=jobs.company(subject);
                Access.owner(owner,company.owner);
                if(!Set.of("DRAFT","REJECTED").contains(company.status)) throw conflict("Documents can only be added to draft or rejected companies.");
            }
            default -> throw bad("Unknown file category.");
        }
        if(file.isEmpty()) throw bad("Choose a non-empty file.");
        String name=Objects.toString(file.getOriginalFilename(),"file").replace('\\','/');
        name=name.substring(name.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]","");
        if(name.length()>220) throw bad("The filename is too long.");
        String extension=name.toLowerCase(Locale.ROOT);
        byte[] bytes=file.getBytes();
        String type=tika.detect(bytes);
        boolean pdf=extension.endsWith(".pdf") && type.equals("application/pdf");
        boolean docx=extension.endsWith(".docx") && isDocx(bytes);
        boolean image=(extension.endsWith(".png")&&type.equals("image/png")) ||
            ((extension.endsWith(".jpg")||extension.endsWith(".jpeg"))&&type.equals("image/jpeg"));
        if(!(purpose.equals("resume")?(pdf||docx):purpose.equals("photo")?image:(pdf||docx||image)))
            throw bad(purpose.equals("resume")?"Upload a valid PDF or DOCX resume.":"Upload an approved file type.");
        if(docx) type=DOCX;
        java.nio.file.Files.createDirectories(root);
        String key=UUID.randomUUID().toString();
        Path path=root.resolve(key);
        java.nio.file.Files.write(path,bytes,StandardOpenOption.CREATE_NEW);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if(status!=STATUS_COMMITTED) try { java.nio.file.Files.deleteIfExists(path); }
                catch(IOException ex) { org.slf4j.LoggerFactory.getLogger(FileService.class).warn("File cleanup failed for {}",key,ex); }
            }
        });
        StoredFile stored=new StoredFile();
        stored.owner=owner;
        stored.purpose=purpose;
        stored.subject=subject;
        stored.storageKey=key;
        stored.originalName=name;
        stored.contentType=type;
        stored.size=bytes.length;
        files.save(stored);
        if(purpose.equals("resume")) profile.resumeId=stored.id;
        return fileView(stored);
    }

    private boolean isDocx(byte[] bytes) {
        try(var archive=new ZipInputStream(new ByteArrayInputStream(bytes))) {
            boolean types=false,document=false;
            long decompressed=0;
            byte[] buffer=new byte[8192];
            for(ZipEntry entry; (entry=archive.getNextEntry())!=null;) {
                if(entry.getName().equals("[Content_Types].xml")) {
                    byte[] manifest=archive.readNBytes(65537);
                    if(manifest.length>65536 || !wordManifest(manifest)) return false;
                    decompressed+=manifest.length;
                    types=true;
                }
                document|=entry.getName().equals("word/document.xml") && !entry.isDirectory();
                for(int count;(count=archive.read(buffer))!=-1;) {
                    decompressed+=count;
                    if(decompressed>32L*1024*1024) return false;
                }
            }
            return types&&document;
        } catch(IOException ex) { return false; }
    }

    @Transactional(readOnly=true)
    List<Map<String,Object>> list(Account user,String purpose,Long companyId) {
        Account owner=user;
        if(purpose.equals("company")) {
            if(companyId==null) throw bad("Select a company.");
            owner=jobs.company(companyId).owner;
            if(user.role!=Role.ADMIN) Access.owner(user,owner);
        }
        return files.findByOwnerIdAndPurposeOrderByIdDesc(owner.id,purpose).stream()
            .filter(f -> companyId==null || Objects.equals(f.subject,companyId)).map(this::fileView).toList();
    }

    @Transactional
    ResponseEntity<Resource> download(Account user,long id,boolean preview) {
        StoredFile file=files.findById(id).orElseThrow(ApiErrors::absent);
        boolean allowed=Objects.equals(user.id,file.owner.id) ||
            (user.role==Role.ADMIN && file.purpose.equals("company")) ||
            (user.role==Role.RECRUITER && Set.of("resume","photo","project").contains(file.purpose)
                && applications.existsByCandidateIdAndJobOwnerId(file.owner.id,user.id));
        if(!allowed) throw forbidden("You do not have access to this file.");
        Resource content=new FileSystemResource(root.resolve(file.storageKey));
        if(!content.exists()) throw absent();
        if(!user.id.equals(file.owner.id) || file.purpose.equals("resume")) activity.log(user,"FILE_ACCESSED",file.purpose,id,null);
        if(preview && file.contentType.equals(DOCX)) {
            byte[] extracted=wordText(content).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return ResponseEntity.ok()
                .contentType(new MediaType("text","plain",java.nio.charset.StandardCharsets.UTF_8))
                .contentLength(extracted.length).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.inline().filename("resume-preview.txt").build().toString())
                .body(new ByteArrayResource(extracted));
        }
        boolean inline=preview && (file.contentType.equals("application/pdf") || file.contentType.startsWith("image/"));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType)).contentLength(file.size)
            .header(HttpHeaders.CONTENT_DISPOSITION,(inline?ContentDisposition.inline():ContentDisposition.attachment())
                .filename(file.originalName,java.nio.charset.StandardCharsets.UTF_8).build().toString())
            .cacheControl(CacheControl.noStore()).body(content);
    }

    private XMLInputFactory xmlParser() {
        XMLInputFactory parser=XMLInputFactory.newFactory();
        parser.setProperty(XMLInputFactory.SUPPORT_DTD,false);
        parser.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES,false);
        return parser;
    }

    private boolean wordManifest(byte[] manifest) {
        try {
            XMLStreamReader xml=xmlParser().createXMLStreamReader(new ByteArrayInputStream(manifest));
            try {
                while(xml.hasNext()) {
                    if(xml.next()==XMLStreamConstants.START_ELEMENT && xml.getLocalName().equals("Override") &&
                        "/word/document.xml".equals(xml.getAttributeValue(null,"PartName")) &&
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"
                            .equals(xml.getAttributeValue(null,"ContentType"))) return true;
                }
            } finally {
                xml.close();
            }
        } catch(XMLStreamException ex) {
            return false;
        }
        return false;
    }

    private String wordText(Resource resource) {
        XMLInputFactory parser=xmlParser();
        try(var archive=new ZipInputStream(resource.getInputStream())) {
            for(ZipEntry entry;(entry=archive.getNextEntry())!=null;) {
                if(!entry.getName().equals("word/document.xml")) continue;
                XMLStreamReader xml=parser.createXMLStreamReader(archive);
                try {
                    StringBuilder preview=new StringBuilder();
                    while(xml.hasNext() && preview.length()<40000) {
                        int event=xml.next();
                        if(event==XMLStreamConstants.START_ELEMENT && xml.getLocalName().equals("t")) {
                            String run=xml.getElementText();
                            preview.append(run,0,Math.min(run.length(),40000-preview.length()));
                        }
                        if(event==XMLStreamConstants.END_ELEMENT && xml.getLocalName().equals("p")) preview.append('\n');
                    }
                    return preview.isEmpty()?"No text was found in this document.":preview.toString();
                } finally {
                    xml.close();
                }
            }
        } catch(IOException | XMLStreamException ex) {
            throw bad("A text preview could not be generated for this DOCX file.");
        }
        throw bad("The DOCX document body is missing.");
    }

    Map<String,Object> fileView(StoredFile file) {
        return view("id",file.id,"name",file.originalName,"type",file.contentType,"size",file.size,"created",file.created,"subject",file.subject);
    }
}
