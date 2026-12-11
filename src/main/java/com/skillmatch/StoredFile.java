package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="stored_files")
public class StoredFile {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    String purpose;
    Long subject;
    String storageKey;
    String originalName;
    String contentType;
    long size;
    Instant created = Instant.now();
}
