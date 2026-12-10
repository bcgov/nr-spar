package ca.bc.gov.backendstartapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An override accepted for a seedlot, with its reason. One per type for a seedlot.
 *
 * <p>No bean-validation annotations: submit validation checks these fields after trimming and
 * reports field errors such as {@code overrides[0].overrideComment}.
 */
@Schema(description = "An override accepted for a seedlot, with its reason.")
public record SeedlotOverrideDto(
    @Schema(
            description = "Override type code. Required.",
            example = "BEC",
            requiredMode = Schema.RequiredMode.REQUIRED,
            maxLength = 3)
        String overrideTypeCode,
    @Schema(
            description = "Override type description. Filled on read, ignored on update.",
            example = "BEC Data Override",
            accessMode = Schema.AccessMode.READ_ONLY)
        String overrideTypeDescription,
    @Schema(
            description = "Why the override was accepted. Required.",
            example = "Collection area spans two BEC zones",
            requiredMode = Schema.RequiredMode.REQUIRED,
            maxLength = 2000)
        String overrideComment) {}
