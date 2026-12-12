package ca.bc.gov.oracleapi.response;

import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.http.ResponseEntity;

/** Successful mutation body and the activity version to return with it. */
public record ActivityMutationResult<T>(T body, LocalDateTime updateTimestamp) {

  public static final String UPDATE_TIMESTAMP_HEADER = "X-Activity-Update-Timestamp";

  public ActivityMutationResult {
    Objects.requireNonNull(updateTimestamp, "updateTimestamp");
  }

  public ResponseEntity<T> toResponseEntity() {
    return toResponseEntity(body);
  }

  public <R> ResponseEntity<R> toResponseEntity(R responseBody) {
    return ResponseEntity.ok()
        .header(UPDATE_TIMESTAMP_HEADER, updateTimestamp.toString())
        .body(responseBody);
  }
}
