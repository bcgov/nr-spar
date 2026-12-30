import React from 'react';
import {
  Column, DatePicker, DatePickerInput, Row
} from '@carbon/react';

import { GerminationTestHeaderType } from '../../../../types/consep/GerminationType';
import { DATE_FORMAT } from './constants';
import { ActivityDatesType, isoToJsDate } from './utils';
import GermDatePicker from './GermDatePicker';

type EditableField = keyof ActivityDatesType;

type ActivityDatesProps = {
  header: GerminationTestHeaderType;
  dates: ActivityDatesType;
  errors: Partial<Record<EditableField, string>>;
  isEditable: boolean;
  onChange: (field: EditableField, isoDate: string | undefined) => void;
};

const DERIVED: Array<{ key: keyof GerminationTestHeaderType; label: string }> = [
  { key: 'soakEndDate', label: 'Soak end' },
  { key: 'drybackStartDate', label: 'Dryback' },
  { key: 'warmStratStartDate', label: 'Warm strat' },
  { key: 'stratStartDt', label: 'Cold strat' },
  { key: 'germinatorEntry', label: 'Into germinator' }
];

const COLUMNS = ['Withdrawal date', 'Begin date', ...DERIVED.map((d) => d.label), 'Test end'];

/**
 * The test's dates as one row, withdrawal first (#2945, Sprint 68 feedback).
 * Withdrawal, begin and test end are entered here; soak end through
 * into-germinator are set by the germinator tray workflow and only shown.
 * Each field keeps its own (visually hidden) label for screen readers.
 */
const ActivityDates = ({
  header, dates, errors, isEditable, onChange
}: ActivityDatesProps) => {
  const renderPicker = (field: EditableField, label: string) => (
    <GermDatePicker
      id={`germ-activity-${field}`}
      label={label}
      hideLabel
      value={dates[field]}
      error={errors[field]}
      disabled={!isEditable}
      onChange={(isoDate) => onChange(field, isoDate)}
    />
  );

  return (
    <Row className="consep-germination-content-activity-dates">
      <Column>
        <table className="germ-activity-table">
          <thead>
            <tr>
              {COLUMNS.map((label) => <th key={label} scope="col">{label}</th>)}
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>{renderPicker('seedWithdrawalDate', 'Withdrawal date')}</td>
              <td>{renderPicker('beginDate', 'Begin date')}</td>
              {DERIVED.map(({ key, label }) => {
                const iso = (header[key] as string | undefined)?.slice(0, 10);
                return (
                  <td key={key}>
                    {/* Derived per the spec: a date picker in look only, never editable here. */}
                    <DatePicker
                      datePickerType="single"
                      dateFormat={DATE_FORMAT}
                      readOnly
                      value={iso ? [isoToJsDate(iso)] : []}
                    >
                      <DatePickerInput
                        id={`germ-activity-${key}`}
                        labelText={label}
                        hideLabel
                        placeholder=""
                        size="sm"
                      />
                    </DatePicker>
                  </td>
                );
              })}
              <td>{renderPicker('endDate', 'Test end')}</td>
            </tr>
          </tbody>
        </table>
      </Column>
    </Row>
  );
};

export default ActivityDates;
