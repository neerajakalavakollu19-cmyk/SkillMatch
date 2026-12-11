package com.skillmatch;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="saved_jobs", uniqueConstraints=@UniqueConstraint(columnNames={"owner_id","job_id"}))
public class SavedJob {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Version long version;
    @ManyToOne(optional=false) Account owner;
    @ManyToOne(optional=false) Job job;
}
