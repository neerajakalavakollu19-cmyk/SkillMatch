package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="jobs", indexes={@Index(columnList="status,deadline"),@Index(columnList="title")})
public class Job {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    @ManyToOne(optional=false) Company company;
    @Column(nullable=false) String title;
    @Column(nullable=false) String location;
    @Column(nullable=false) String employment;
    @Column(nullable=false) LocalDate deadline;
    @Column(nullable=false) String status = "DRAFT";
    int experienceMin;
    int experienceMax;
    int salaryMin;
    int salaryMax;
    int vacancies;
    @Lob String details;
    @Column(length=2200) String skillSearch;
    String reason;
    Instant created = Instant.now();
    Instant updated = Instant.now();
}
