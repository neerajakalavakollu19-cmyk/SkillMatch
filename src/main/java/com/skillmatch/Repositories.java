package com.skillmatch;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

interface Accounts extends JpaRepository<Account, Long> {
    Optional<Account> findByEmail(String email);
    @Query("""
        select a from Account a where a.role = :role and
        (lower(a.name) like :pattern escape '!' or lower(a.email) like :pattern escape '!')
        """)
    Page<Account> search(@Param("role") Role role,@Param("pattern") String pattern,Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> lock(@Param("id") long id);
}
interface Profiles extends JpaRepository<Profile, Long> {
    Optional<Profile> findByOwnerId(long id);
}
interface Companies extends JpaRepository<Company, Long> {
    List<Company> findByOwnerIdOrderByIdDesc(long id);
}
interface Jobs extends JpaRepository<Job, Long>, JpaSpecificationExecutor<Job> {
    List<Job> findByOwnerIdOrderByIdDesc(long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from Job j where j.id = :id")
    Optional<Job> lockForApplication(@Param("id") long id);
}
interface Submissions extends JpaRepository<Submission, Long> {
    boolean existsByCandidateIdAndJobId(long candidate, long job);
    boolean existsByCandidateIdAndJobOwnerId(long candidate, long recruiter);
    List<Submission> findByCandidateIdOrderByIdDesc(long candidate);
    List<Submission> findByJobOwnerIdOrderByIdDesc(long recruiter);
    @Query("""
        select s from Submission s where
        (:candidate is null or s.candidate.id = :candidate) and
        (:recruiter is null or s.job.owner.id = :recruiter) and
        (:job is null or s.job.id = :job) and (:status is null or s.status = :status)
        """)
    Page<Submission> search(@Param("candidate") Long candidate,@Param("recruiter") Long recruiter,@Param("job") Long job,
                            @Param("status") String status,Pageable page);
}
interface Histories extends JpaRepository<History, Long> {
    List<History> findByApplicationIdOrderByIdAsc(long id);
}
interface Interviews extends JpaRepository<Interview, Long> {
    List<Interview> findByApplicationIdOrderByIdDesc(long id);
    List<Interview> findByStatusAndRemindedFalseAndStartsBetween(String status, Instant from, Instant to);
}
interface Notices extends JpaRepository<Notice, Long> {
    List<Notice> findByOwnerIdOrderByIdDesc(long id);
}
interface Files extends JpaRepository<StoredFile, Long> {
    List<StoredFile> findByOwnerIdAndPurposeOrderByIdDesc(long owner, String purpose);
}
interface SavedJobs extends JpaRepository<SavedJob, Long> {
    List<SavedJob> findByOwnerIdOrderByIdDesc(long owner);
    Optional<SavedJob> findByOwnerIdAndJobId(long owner, long job);
}
interface Audits extends JpaRepository<Audit, Long> {}
interface AccountTokens extends JpaRepository<AccountToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AccountToken> findByDigest(String digest);
}
interface ContentReports extends JpaRepository<ContentReport, Long> {}
