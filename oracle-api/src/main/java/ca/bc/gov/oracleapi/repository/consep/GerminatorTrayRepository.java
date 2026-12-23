package ca.bc.gov.oracleapi.repository.consep;

import ca.bc.gov.oracleapi.dto.consep.GerminatorTraySearchResponseDto;
import ca.bc.gov.oracleapi.entity.consep.GerminatorTrayEntity;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * This interface enables the germinator tray entity from consep to be retrieved from the database.
 */
public interface GerminatorTrayRepository extends JpaRepository<GerminatorTrayEntity, Integer> {

  /**
   * Delete the tray by ID only if its revision count still matches (optimistic lock).
   *
   * @param germinatorTrayId the tray ID to delete
   * @param revisionCount    the revision count the caller read
   * @return the number of rows deleted (0 or 1)
   */
  @Modifying
  @Transactional
  @Query(
      """
      DELETE FROM GerminatorTrayEntity t
       WHERE t.germinatorTrayId = :germinatorTrayId
         AND t.revisionCount = :revisionCount
      """)
  int deleteByGerminatorTrayIdAndRevisionCount(
      @Param("germinatorTrayId") Integer germinatorTrayId,
      @Param("revisionCount") Long revisionCount
  );

  /**
   * Set the germinator ID and bump the revision count, only if the revision count still matches
   * the one the caller read (optimistic lock).
   *
   * @param germinatorTrayId the tray ID
   * @param germinatorId     the germinator ID, or null to unassign
   * @param revisionCount    the revision count the caller read
   * @return the number of rows updated (0 or 1)
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Transactional
  @Query(
      """
      UPDATE GerminatorTrayEntity t
         SET t.germinatorId = :germinatorId,
             t.revisionCount = t.revisionCount + 1
       WHERE t.germinatorTrayId = :germinatorTrayId
         AND t.revisionCount = :revisionCount
      """)
  int updateGerminatorIdWhereRevisionMatches(
      @Param("germinatorTrayId") Integer germinatorTrayId,
      @Param("germinatorId") String germinatorId,
      @Param("revisionCount") Long revisionCount
  );

  /** Trays by ID, in ID order; IDs that do not exist are left out. */
  @Query(
      """
      SELECT new ca.bc.gov.oracleapi.dto.consep.GerminatorTraySearchResponseDto(
          tray.germinatorTrayId,
          tray.activityTypeCd,
          tray.actualStartDate,
          tray.dateCreated,
          tray.revisionCount,
          tray.systemTrayNo,
          tray.germinatorId
      )
      FROM GerminatorTrayEntity tray
      WHERE tray.germinatorTrayId IN :germinatorTrayIds
      ORDER BY tray.germinatorTrayId
      """)
  List<GerminatorTraySearchResponseDto> findTraysByIds(
      @Param("germinatorTrayIds") List<Integer> germinatorTrayIds
  );

  /**
   * Tray search. Optional list/date params use a "none" flag plus a non-empty/dummy value (empty IN
   * lists and null temporals are not portable). Dates are inclusive of whole days: pass the
   * start of the "from" day and the start of the day after "to". Contents filters sit inside one
   * EXISTS so they must all match the same test; displayed dates are MIN over all the tray's tests
   * and revisedEndDate is MAX over their activities.
   */
  @Query(
      """
      SELECT new ca.bc.gov.oracleapi.dto.consep.GerminatorTraySearchResponseDto(
          tray.germinatorTrayId,
          tray.activityTypeCd,
          tray.actualStartDate,
          tray.dateCreated,
          tray.revisionCount,
          tray.systemTrayNo,
          tray.germinatorId,
          (SELECT MIN(c.soakStartDate) FROM GerminationTrayContentsEntity c WHERE c.germinatorTrayId = tray.germinatorTrayId),
          (SELECT MIN(c.soakEndDate) FROM GerminationTrayContentsEntity c WHERE c.germinatorTrayId = tray.germinatorTrayId),
          (SELECT MIN(c.warmStratStartDate) FROM GerminationTrayContentsEntity c WHERE c.germinatorTrayId = tray.germinatorTrayId),
          (SELECT MIN(c.drybackStartDate) FROM GerminationTrayContentsEntity c WHERE c.germinatorTrayId = tray.germinatorTrayId),
          (SELECT MIN(c.stratStartDate) FROM GerminationTrayContentsEntity c WHERE c.germinatorTrayId = tray.germinatorTrayId),
          (SELECT MIN(c.germinatorEntry) FROM GerminationTrayContentsEntity c WHERE c.germinatorTrayId = tray.germinatorTrayId),
          (SELECT MAX(a2.revisedEndDate)
             FROM TestResultEntity tr2
             JOIN ActivityEntity a2 ON a2.riaKey = tr2.riaKey
            WHERE tr2.germinatorTrayId = tray.germinatorTrayId)
      )
      FROM GerminatorTrayEntity tray
      WHERE (:noTrayIds = true OR tray.germinatorTrayId IN :trayIds)
        AND (:noTestTypes = true OR tray.activityTypeCd IN :testTypes)
        AND (:noStartRange = true OR (tray.actualStartDate >= :startFrom AND tray.actualStartDate < :startTo))
        AND (:noActivityFilter = true OR EXISTS (
          SELECT tr.riaKey
          FROM TestResultEntity tr
          JOIN ActivityEntity a
            ON a.riaKey = tr.riaKey
          WHERE tr.germinatorTrayId = tray.germinatorTrayId
            AND (
              :seedlotOrFamilyLot IS NULL
              OR a.seedlotNumber = :seedlotOrFamilyLot
              OR a.familyLotNumber = :seedlotOrFamilyLot
            )
            AND (:requestId IS NULL OR a.requestId = :requestId)
            AND (:itemId IS NULL OR a.itemId = :itemId)
        ))
        AND (:noContentsFilter = true OR EXISTS (
          SELECT tc.riaSkey
          FROM GerminationTrayContentsEntity tc
          WHERE tc.germinatorTrayId = tray.germinatorTrayId
            AND (:noActivityIds = true OR tc.standardActivityId IN :activityIds)
            AND (:species IS NULL OR tc.vegetationSt = :species)
            AND (:requestType IS NULL OR tc.requestTypeSt = :requestType)
            AND (:noEntryRange = true OR (tc.germinatorEntry >= :entryFrom AND tc.germinatorEntry < :entryTo))
            AND (:noDrybackRange = true OR (tc.drybackStartDate >= :drybackFrom AND tc.drybackStartDate < :drybackTo))
            AND (:noStratRange = true OR (tc.stratStartDate >= :stratFrom AND tc.stratStartDate < :stratTo))
        ))
      ORDER BY tray.germinatorTrayId
      """)
  List<GerminatorTraySearchResponseDto> searchGerminatorTrays(
      @Param("noTrayIds") boolean noTrayIds,
      @Param("trayIds") List<Integer> trayIds,
      @Param("noTestTypes") boolean noTestTypes,
      @Param("testTypes") List<String> testTypes,
      @Param("noActivityIds") boolean noActivityIds,
      @Param("activityIds") List<String> activityIds,
      @Param("noActivityFilter") boolean noActivityFilter,
      @Param("seedlotOrFamilyLot") String seedlotOrFamilyLot,
      @Param("requestId") String requestId,
      @Param("itemId") String itemId,
      @Param("noContentsFilter") boolean noContentsFilter,
      @Param("species") String species,
      @Param("requestType") String requestType,
      @Param("noStartRange") boolean noStartRange,
      @Param("startFrom") LocalDateTime startFrom,
      @Param("startTo") LocalDateTime startTo,
      @Param("noEntryRange") boolean noEntryRange,
      @Param("entryFrom") LocalDateTime entryFrom,
      @Param("entryTo") LocalDateTime entryTo,
      @Param("noDrybackRange") boolean noDrybackRange,
      @Param("drybackFrom") LocalDateTime drybackFrom,
      @Param("drybackTo") LocalDateTime drybackTo,
      @Param("noStratRange") boolean noStratRange,
      @Param("stratFrom") LocalDateTime stratFrom,
      @Param("stratTo") LocalDateTime stratTo
  );
}
