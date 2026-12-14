import React from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Row,
  Column,
  Checkbox,
  CheckboxGroup,
  ComboBox,
  DatePicker,
  DatePickerInput,
  RadioButton,
  RadioButtonGroup
} from '@carbon/react';

import ClientAndCodeInput from '../../../../../components/ClientAndCodeInput';
import SearchFilterPopover from '../../../../../components/CONSEP/SearchFilterPopover';
import getFundingSources from '../../../../../api-service/fundingSourcesAPI';
import ComboBoxEvent from '../../../../../types/ComboBoxEvent';
import { StringInputType } from '../../../../../types/FormInputType';
import { getMultiOptList } from '../../../../../utils/MultiOptionsUtils';
import {
  DATE_FORMAT, dateField, getErrorMessage, hasValidationErrors, toDate, toIsoDate,
  updateSearchParams
} from '../../../../../utils/ConsepSearchUtils';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../../../../config/TimeUnits';
import {
  dateRanges, errorMessages, extractoryTextConfig, requestAgencyTextConfig,
  requestStatusLabels, requestTypeLabels
} from '../constants';
import { CspRequestSearchRequest, CspRequestSearchValidation } from '../definitions';

type AdvancedFiltersProps = {
  searchParams: CspRequestSearchRequest;
  setSearchParams: React.Dispatch<React.SetStateAction<CspRequestSearchRequest>>;
  validateSearch: CspRequestSearchValidation;
  setValidateSearch: React.Dispatch<React.SetStateAction<CspRequestSearchValidation>>;
  onClose: () => void;
  anchorRef: React.RefObject<HTMLElement | null>;
  onSaveCriteria: () => void;
  isSavingCriteria: boolean;
  onClearFilters: () => void;
  /** Changes when filters are cleared, so the (uncontrolled) agency inputs start empty. */
  clientInputsResetKey: number;
};

type ListKey = 'requestTypes' | 'requestStatuses';

const AdvancedFilters = ({
  searchParams,
  setSearchParams,
  validateSearch,
  setValidateSearch,
  onClose,
  anchorRef,
  onSaveCriteria,
  isSavingCriteria,
  onClearFilters,
  clientInputsResetKey
}: AdvancedFiltersProps) => {
  const fundingSourceQuery = useQuery({
    queryKey: ['funding-sources'],
    queryFn: getFundingSources,
    select: (data) => getMultiOptList(data, true, true),
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS
  });

  const handleListChange = (listKey: ListKey, code: string, checked: boolean) => {
    const current = searchParams[listKey] ?? [];
    const updated = checked ? [...current, code] : current.filter((c) => c !== code);

    setSearchParams((prev) => updateSearchParams(prev, listKey, updated));
    setValidateSearch((prev) => ({
      ...prev,
      [listKey]: {
        error: updated.length === 0,
        errorMessage: updated.length === 0 ? errorMessages[listKey] : ''
      }
    }));
  };

  const handleClientAndCode = (
    prefix: 'extractory' | 'requestAgency',
    clientInput: StringInputType,
    locationCodeInput: StringInputType
  ) => {
    setSearchParams((prev) => {
      const updated = updateSearchParams(prev, `${prefix}ClientNumber`, clientInput.value || null);
      return updateSearchParams(updated, `${prefix}LocationCode`, locationCodeInput.value || null);
    });
    setValidateSearch((prev) => ({
      ...prev,
      [`${prefix}Client`]: { error: clientInput.isInvalid, errorMessage: '' },
      [`${prefix}Location`]: { error: locationCodeInput.isInvalid, errorMessage: '' }
    }));
  };

  const handleDateChange = (key: keyof CspRequestSearchRequest, dates: Date[]) => {
    const value = toIsoDate(dates?.[0]);
    setSearchParams((prev) => updateSearchParams(prev, key, value ?? null));
  };

  const renderCheckboxList = (
    listKey: ListKey,
    legendText: string,
    labels: Record<string, string>
  ) => (
    <CheckboxGroup
      className={`csp-${listKey}`}
      legendText={legendText}
      orientation="horizontal"
      invalid={validateSearch[listKey].error}
      invalidText={validateSearch[listKey].errorMessage}
    >
      {Object.entries(labels).map(([code, label]) => (
        <Checkbox
          key={code}
          id={`csp-${listKey}-${code}`}
          labelText={label}
          checked={!!searchParams[listKey]?.includes(code)}
          onChange={(e: React.ChangeEvent<HTMLInputElement>) => {
            handleListChange(listKey, code, e.target.checked);
          }}
        />
      ))}
    </CheckboxGroup>
  );

  const renderDatePicker = (
    key: keyof CspRequestSearchRequest,
    labelText: string,
    minDate?: string
  ) => (
    <DatePicker
      datePickerType="single"
      className="advanced-date-input"
      dateFormat={DATE_FORMAT}
      minDate={minDate ?? dateField.minStartDate}
      maxDate={dateField.maxEndDate}
      onChange={(dates: Date[]) => handleDateChange(key, dates)}
      value={toDate(searchParams[key] as string | undefined)}
    >
      <DatePickerInput
        id={`csp-${key}-input`}
        placeholder={dateField.placeholderText}
        labelText={labelText}
        autoComplete="off"
      />
    </DatePicker>
  );

  return (
    <SearchFilterPopover
      anchorRef={anchorRef}
      onClose={onClose}
      onSaveCriteria={onSaveCriteria}
      isSavingCriteria={isSavingCriteria}
      hasValidationErrors={hasValidationErrors(validateSearch)}
      onClearFilters={onClearFilters}
      errorMessage={
        fundingSourceQuery.isError
          ? `Failed to load dropdown list options: ${getErrorMessage(fundingSourceQuery.error)}`
          : undefined
      }
    >
      <Row>
        <Column>
          {renderCheckboxList('requestTypes', 'Request type', requestTypeLabels)}
        </Column>
      </Row>
      <Row>
        <Column>
          {renderCheckboxList('requestStatuses', 'Request status', requestStatusLabels)}
        </Column>
      </Row>
      <Row>
        <Column md={2} lg={4}>
          <RadioButtonGroup
            legendText="Priority"
            name="csp-priority"
            orientation="vertical"
            valueSelected={searchParams.priority ?? 'both'}
            onChange={(value: string) => {
              setSearchParams((prev) => updateSearchParams(
                prev,
                'priority',
                value === 'both' ? null : value as CspRequestSearchRequest['priority']
              ));
            }}
          >
            <RadioButton id="csp-priority-both" labelText="Priority and non-priority" value="both" />
            <RadioButton id="csp-priority-only" labelText="Priority requests" value="priority" />
            <RadioButton id="csp-priority-non" labelText="Non-priority requests" value="nonPriority" />
          </RadioButtonGroup>
        </Column>
        <Column md={2} lg={4}>
          <RadioButtonGroup
            legendText="Displayed data"
            name="csp-displayed-data"
            orientation="vertical"
            valueSelected={searchParams.perOwner ? 'owner' : 'request'}
            onChange={(value: string) => {
              setSearchParams((prev) => updateSearchParams(prev, 'perOwner', value === 'owner' ? true : null));
            }}
          >
            <RadioButton id="csp-display-request" labelText="One line per request" value="request" />
            <RadioButton
              id="csp-display-owner"
              labelText="One line per original owner, prorated"
              value="owner"
            />
          </RadioButtonGroup>
        </Column>
        <Column md={2} lg={4}>
          <RadioButtonGroup
            legendText="Critical dates"
            name="csp-critical-dates"
            orientation="vertical"
            disabled={!!searchParams.perOwner}
            helperText={searchParams.perOwner ? 'Owner lines always show actual dates' : undefined}
            valueSelected={searchParams.perOwner ? 'ACTUAL' : searchParams.dates ?? 'ACTUAL'}
            onChange={(value: string) => {
              setSearchParams((prev) => updateSearchParams(prev, 'dates', value as CspRequestSearchRequest['dates']));
            }}
          >
            <RadioButton id="csp-dates-planned" labelText="Planned complete" value="PLANNED" />
            <RadioButton id="csp-dates-actual" labelText="Actual complete" value="ACTUAL" />
          </RadioButtonGroup>
        </Column>
        <Column md={2} lg={4}>
          <ComboBox
            id="csp-funding-source-input"
            titleText="Funding source"
            items={fundingSourceQuery.data ?? []}
            onChange={(e: ComboBoxEvent) => {
              setSearchParams((prev) => updateSearchParams(prev, 'fundingSource', e.selectedItem?.code ?? null));
            }}
            selectedItem={fundingSourceQuery.data?.find(
              (o) => o.code === searchParams.fundingSource
            ) ?? null}
          />
        </Column>
      </Row>
      <Row>
        <Column md={4} lg={8}>
          <ClientAndCodeInput
            key={`extractory-${clientInputsResetKey}`}
            checkboxId="csp-extractory-default"
            clientInput={{
              id: 'csp-extractory-agency',
              value: searchParams.extractoryClientNumber ?? '',
              isInvalid: validateSearch.extractoryClient.error
            }}
            locationCodeInput={{
              id: 'csp-extractory-location',
              value: searchParams.extractoryLocationCode ?? '',
              isInvalid: validateSearch.extractoryLocation.error
            }}
            textConfig={extractoryTextConfig}
            setClientAndCode={(client, location) => handleClientAndCode('extractory', client, location)}
            allowEmpty
            modalLabel="CSP request search"
          />
        </Column>
        <Column md={4} lg={8}>
          <ClientAndCodeInput
            key={`request-agency-${clientInputsResetKey}`}
            checkboxId="csp-request-agency-default"
            clientInput={{
              id: 'csp-request-agency',
              value: searchParams.requestAgencyClientNumber ?? '',
              isInvalid: validateSearch.requestAgencyClient.error
            }}
            locationCodeInput={{
              id: 'csp-request-agency-location',
              value: searchParams.requestAgencyLocationCode ?? '',
              isInvalid: validateSearch.requestAgencyLocation.error
            }}
            textConfig={requestAgencyTextConfig}
            setClientAndCode={(client, location) => handleClientAndCode('requestAgency', client, location)}
            allowEmpty
            modalLabel="CSP request search"
          />
        </Column>
      </Row>
      {[0, 2, 4].map((start) => (
        <Row key={`csp-date-row-${start}`}>
          {dateRanges.slice(start, start + 2).flatMap((range) => [
            <Column md={2} lg={4} key={range.from}>
              {renderDatePicker(range.from, `${range.label} from`)}
            </Column>,
            <Column md={2} lg={4} key={range.to}>
              {renderDatePicker(
                range.to,
                `${range.label} to`,
                searchParams[range.from] as string | undefined
              )}
            </Column>
          ])}
        </Row>
      ))}
    </SearchFilterPopover>
  );
};

export default AdvancedFilters;
