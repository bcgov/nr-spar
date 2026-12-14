package ca.bc.gov.oracleapi.dto.consep;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * This class represents a {@link ca.bc.gov.oracleapi.entity.consep.CspRequestSearchColumns} row.
 */
@Schema(description = "Search response for the CSP request search API")
public record CspRequestSearchResponseDto(
    Integer requestSkey,
    String reqId,
    String requestItem,
    String itemId,
    String requestTypeSt,
    String sprRqstStatusSt,
    String sprRqstStsDsc,
    LocalDateTime priorityDt,
    String species,
    String requestComment,
    String seedlotSample,
    String seedlotDisplay,
    String seedlotClass,
    BigDecimal noOfContainers,
    BigDecimal clctnVolume,
    BigDecimal seedQuantity,
    BigDecimal originalSeedQty,
    BigDecimal originalPotentialTrees,
    String extrctCliNumber,
    String extrctCliLocnCd,
    String extrctCliAcrnm,
    String extrctCliName,
    String extrctCliCity,
    String rqstCliNumber,
    String rqstCliLocnCd,
    String rqstCliAcrnm,
    String rqstCliName,
    String rqstCliCity,
    String sparFundSrceSt,
    String sparFundSrceDsc,
    Integer multipleOwner,
    Integer requestYr,
    Integer requestSequence,
    String sampleId,
    LocalDateTime lstTscCmntDt,
    LocalDateTime coneSeedRcvdDt,
    LocalDateTime prcndDt,
    LocalDateTime registeredDt,
    LocalDateTime extrctDt,
    LocalDateTime blendedDt,
    LocalDateTime testingCmpltDt,
    LocalDateTime processDt,
    LocalDateTime processngCmpltDt,
    LocalDateTime lngtermStrgStDt
) {
}
