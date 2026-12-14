package ca.bc.gov.oracleapi.entity.consep;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Columns shared by the three cone and seed processing (CSP) request search views: CNS10SEEDPLN
 * (planned dates), CNS10SEEDACT (actual dates) and CNS10SEEDACT_OWNERS (one row per original
 * owner, prorated, actual dates). The views have identical column lists.
 *
 * <p>The views have no key, and the owner columns are null when a seedlot has no recorded owner.
 * Hibernate drops rows whose composite id is partly null, so each view is read through a
 * subselect that adds {@code ROW_KEY}: request key, seedlot and owner joined into one string.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class CspRequestSearchColumns {
  /** Select list for the subselect over each view; {@code v} is the view. */
  static final String SELECT_WITH_ROW_KEY =
      "select v.*, v.REQUEST_SKEY || '|' || v.SEEDLOT_SAMPLE || '|' || v.RQST_CLI_NUMBER"
          + " || '|' || v.RQST_CLI_LOCN_CD as ROW_KEY from ";

  @Id
  @Column(name = "ROW_KEY")
  private String rowKey;

  @Column(name = "REQUEST_SKEY", precision = 10, scale = 0)
  private Integer requestSkey;

  @Column(name = "SEEDLOT_SAMPLE", length = 5)
  private String seedlotSample;

  @Column(name = "RQST_CLI_NUMBER", length = 8)
  private String rqstCliNumber;

  @Column(name = "RQST_CLI_LOCN_CD", length = 2)
  private String rqstCliLocnCd;

  @Column(name = "REQ_ID", length = 11)
  private String reqId;

  @Column(name = "REQUEST_ITEM", length = 12)
  private String requestItem;

  @Column(name = "ITEM_ID", length = 1)
  private String itemId;

  @Column(name = "REQUEST_TYPE_ST", length = 3)
  private String requestTypeSt;

  @Column(name = "SPR_RQST_STATUS_ST", length = 3)
  private String sprRqstStatusSt;

  @Column(name = "SPR_RQST_STS_DSC", length = 3)
  private String sprRqstStsDsc;

  @Column(name = "PRIORITY_DT")
  private LocalDateTime priorityDt;

  @Column(name = "VEGETATION_ST", length = 8)
  private String species;

  @Column(name = "REQUEST_COMMENT", length = 2000)
  private String requestComment;

  @Column(name = "SEEDLOT_DISPLAY", length = 6)
  private String seedlotDisplay;

  @Column(name = "NO_OF_CONTAINERS")
  private BigDecimal noOfContainers;

  @Column(name = "CLCTN_VOLUME")
  private BigDecimal clctnVolume;

  @Column(name = "EXTRCT_CLI_NUMBER", length = 8)
  private String extrctCliNumber;

  @Column(name = "EXTRCT_CLI_LOCN_CD", length = 2)
  private String extrctCliLocnCd;

  @Column(name = "EXTRCT_CLI_ACRNM")
  private String extrctCliAcrnm;

  @Column(name = "EXTRCT_CLI_NAME")
  private String extrctCliName;

  @Column(name = "EXTRCT_CLI_CITY")
  private String extrctCliCity;

  @Column(name = "RQST_CLI_ACRNM")
  private String rqstCliAcrnm;

  @Column(name = "RQST_CLI_NAME")
  private String rqstCliName;

  @Column(name = "RQST_CLI_CITY")
  private String rqstCliCity;

  @Column(name = "SPAR_FUND_SRCE_ST")
  private String sparFundSrceSt;

  @Column(name = "SPAR_FUND_SRCE_DSC")
  private String sparFundSrceDsc;

  @Column(name = "MULTIPLE_OWNER")
  private Integer multipleOwner;

  @Column(name = "REQUEST_YR", precision = 5, scale = 0)
  private Integer requestYr;

  @Column(name = "REQUEST_SEQUENCE", precision = 5, scale = 0)
  private Integer requestSequence;

  @Column(name = "SAMPLE_ID", length = 5)
  private String sampleId;

  @Column(name = "SEED_QUANTITY")
  private BigDecimal seedQuantity;

  @Column(name = "ORIGINAL_SEED_QTY")
  private BigDecimal originalSeedQty;

  @Column(name = "ORIGINAL_POTENTIAL_TREES")
  private BigDecimal originalPotentialTrees;

  @Column(name = "CLASS", length = 2)
  private String seedlotClass;

  @Column(name = "LST_TSC_CMNT_DT")
  private LocalDateTime lstTscCmntDt;

  @Column(name = "CONE_SEED_RCVD_DT")
  private LocalDateTime coneSeedRcvdDt;

  @Column(name = "PRCND_DT")
  private LocalDateTime prcndDt;

  @Column(name = "REGISTERED_DT")
  private LocalDateTime registeredDt;

  @Column(name = "EXTRCT_DT")
  private LocalDateTime extrctDt;

  @Column(name = "BLENDED_DT")
  private LocalDateTime blendedDt;

  @Column(name = "TESTING_CMPLT_DT")
  private LocalDateTime testingCmpltDt;

  @Column(name = "PROCESS_DT")
  private LocalDateTime processDt;

  @Column(name = "PROCESSNG_CMPLT_DT")
  private LocalDateTime processngCmpltDt;

  @Column(name = "LNGTERM_STRG_ST_DT")
  private LocalDateTime lngtermStrgStDt;
}
