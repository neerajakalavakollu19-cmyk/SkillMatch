package com.skillmatch;

import org.springframework.stereotype.Service;

@Service
class Activity {
    final Notices notices;
    final Audits audits;
    Activity(Notices notices,Audits audits) {
        this.notices=notices;
        this.audits=audits;
    }
    void log(Account actor,String action,String type,Long id,String reason) {
        Audit audit=new Audit();
        audit.actor=actor;
        audit.action=action;
        audit.subjectType=type;
        audit.subjectId=id;
        audit.reason=reason;
        audits.save(audit);
    }
    void notify(Account user,String message) {
        Notice notice=new Notice();
        notice.owner=user;
        notice.message=message;
        notices.save(notice);
    }
}
