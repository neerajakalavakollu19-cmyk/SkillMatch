package com.skillmatch;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

@RestControllerAdvice
class ApiErrors {
    static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
    static ResponseStatusException forbidden(String message) { return new ResponseStatusException(HttpStatus.FORBIDDEN,message); }
    static ResponseStatusException absent() { return new ResponseStatusException(HttpStatus.NOT_FOUND,"Record not found"); }
    static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT,message); }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(ProblemDetail.forStatusAndDetail(ex.getStatusCode(),ex.getReason()));
    }
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    ResponseEntity<ProblemDetail> conflict() {
        return error(conflict("The record already exists or was changed. Refresh and try again."));
    }
    @ExceptionHandler({IllegalArgumentException.class, java.time.DateTimeException.class})
    ResponseEntity<ProblemDetail> invalid() { return error(bad("The request contains an invalid value.")); }
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<ProblemDetail> tooLarge() {
        return error(new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The file exceeds the upload limit."));
    }
}
