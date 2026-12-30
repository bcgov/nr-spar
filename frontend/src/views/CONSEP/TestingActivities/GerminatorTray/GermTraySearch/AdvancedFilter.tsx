import React, { useEffect, useRef } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  FlexGrid, Row, Column, ComboBox, Button, TextInput, InlineNotification
} from '@carbon/react';
import { Search } from '@carbon/icons-react';

import ComboBoxEvent from '../../../../../types/ComboBoxEvent';
import getVegCodes from '../../../../../api-service/vegetationCodeAPI';
import { getMultiOptList } from '../../../../../utils/MultiOptionsUtils';
import { getRequestTypes } from '../../../../../api-service/consep/testCodesAPI';
import type { TestCodeType } from '../../../../../types/consep/TestingSearchType';
import type { GermTraySearchRequest } from '../../../../../types/consep/GerminatorTrayType';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../../../../config/TimeUnits';
import DateInput from './DateInput';
import { DATE_RANGES, DateRangeKey } from './constants';
import '../../TestSearch/AdvancedFilter/styles.scss';

type AdvancedFilterProps = {
  criteria: GermTraySearchRequest;
  setField: <K extends keyof GermTraySearchRequest>(key: K, value?: GermTraySearchRequest[K]) => void;
  rangeErrors: Partial<Record<DateRangeKey, string>>;
  requestIdError?: string;
  onSaveAndSearch: () => void;
  isSaving: boolean;
  onClose: () => void;
  anchorRef: React.RefObject<HTMLElement | null>;
};

const ADVANCED_RANGES: DateRangeKey[] = ['actualStartDate', 'dryback', 'stratStart'];

const AdvancedFilter = ({
  criteria, setField, rangeErrors, requestIdError, onSaveAndSearch, isSaving, onClose, anchorRef
}: AdvancedFilterProps) => {
  const popupRef = useRef<HTMLDivElement>(null);

  // Same dismissal as the testing activities filters: click outside or Escape.
  useEffect(() => {
    const dismiss = () => {
      if (popupRef.current?.contains(document.activeElement)) anchorRef.current?.focus();
      onClose();
    };
    const handleClickOutside = (event: MouseEvent) => {
      const target = event.target as HTMLElement;
      if (popupRef.current?.contains(target) || anchorRef.current?.contains(target)) return;
      // Calendars and combobox menus render in portals outside the popup
      if (target.closest('.flatpickr-calendar, .bx--list-box__menu')) return;
      dismiss();
    };
    const handleEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') dismiss();
    };
    document.addEventListener('click', handleClickOutside);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('click', handleClickOutside);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [onClose, anchorRef]);

  const requestTypeQuery = useQuery({
    queryKey: ['request-types'],
    queryFn: getRequestTypes,
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS,
    select: (data: TestCodeType[]) => data?.map((requestType) => requestType.code) ?? []
  });

  const vegCodeQuery = useQuery({
    queryKey: ['vegetation-codes'],
    queryFn: getVegCodes,
    select: (data) => getMultiOptList(data, true, true),
    staleTime: THREE_HOURS,
    gcTime: THREE_HALF_HOURS
  });

  const listError = requestTypeQuery.error ?? vegCodeQuery.error;

  return (
    <div ref={popupRef} className="consep-test-filters-modal" role="dialog" aria-label="Germination tray search">
      <FlexGrid className="consep-test-search-content">
        {listError && (
          <InlineNotification
            lowContrast
            kind="error"
            subtitle={`Failed to load dropdown list options: ${listError.message}`}
          />
        )}
        <Row>
          <Column md={2} lg={4}>
            <ComboBox
              id="germ-tray-species-input"
              titleText="Species"
              items={vegCodeQuery.data ?? []}
              selectedItem={vegCodeQuery.data?.find((o) => o.code === criteria.species) ?? null}
              onChange={(e: ComboBoxEvent) => setField('species', e.selectedItem?.code)}
            />
          </Column>
          <Column md={2} lg={4}>
            <TextInput
              id="germ-tray-request-id-input"
              labelText="Request ID"
              placeholder="Request ID or request item"
              autoComplete="off"
              value={criteria.requestIdOrItem ?? ''}
              invalid={!!requestIdError}
              invalidText={requestIdError}
              onChange={(e: React.ChangeEvent<HTMLInputElement>) => (
                setField('requestIdOrItem', e.target.value.trim().toUpperCase() || undefined)
              )}
            />
          </Column>
          <Column md={2} lg={4}>
            <ComboBox
              id="germ-tray-request-type-input"
              titleText="Request type"
              items={requestTypeQuery.data ?? []}
              selectedItem={criteria.requestType ?? null}
              onChange={(e: ComboBoxEvent) => setField('requestType', e.selectedItem ?? undefined)}
            />
          </Column>
        </Row>
        {ADVANCED_RANGES.map((key) => {
          const { label, from, to } = DATE_RANGES[key];
          return (
            <Row key={key}>
              <Column md={2} lg={4}>
                <DateInput
                  id={`germ-tray-${key}-from`}
                  label={`${label} from`}
                  value={criteria[from] as string | undefined}
                  invalid={!!rangeErrors[key]}
                  onChange={(value) => setField(from, value)}
                />
              </Column>
              <Column md={2} lg={4}>
                <DateInput
                  id={`germ-tray-${key}-to`}
                  label={`${label} to`}
                  value={criteria[to] as string | undefined}
                  minDate={criteria[from] as string | undefined}
                  invalid={!!rangeErrors[key]}
                  onChange={(value) => setField(to, value)}
                />
              </Column>
              {rangeErrors[key] && (
                <Column md={4} lg={8} className="germ-tray-range-error">{rangeErrors[key]}</Column>
              )}
            </Row>
          );
        })}
        <Row className="button-row">
          <Button size="md" type="submit" renderIcon={Search}>Search germ trays</Button>
          <Button size="md" kind="tertiary" disabled={isSaving} onClick={onSaveAndSearch}>
            Save criteria and search
          </Button>
          <Button size="md" kind="ghost" onClick={onClose}>Cancel</Button>
        </Row>
      </FlexGrid>
    </div>
  );
};

export default AdvancedFilter;
