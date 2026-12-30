import React from 'react';
import { DatePicker, DatePickerInput } from '@carbon/react';
import { DATE_FORMAT, dateField } from '../../TestSearch/constants';

const pad = (n: number) => String(n).padStart(2, '0');
/** The local calendar day, so a picked date never shifts a day through UTC. */
const toIsoDay = (date?: Date) => (
  date ? `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}` : undefined
);

type DateInputProps = {
  id: string;
  label: string;
  value?: string;
  minDate?: string;
  invalid?: boolean;
  onChange: (value?: string) => void;
};

const DateInput = ({
  id, label, value, minDate, invalid = false, onChange
}: DateInputProps) => (
  <DatePicker
    datePickerType="single"
    className="germ-tray-date-input"
    dateFormat={DATE_FORMAT}
    minDate={minDate ? new Date(`${minDate}T00:00:00`) : dateField.minStartDate}
    maxDate={dateField.maxEndDate}
    value={value ? new Date(`${value}T00:00:00`) : ''}
    onChange={(dates: Date[]) => onChange(toIsoDay(dates?.[0]))}
  >
    <DatePickerInput
      id={id}
      labelText={label}
      autoComplete="off"
      placeholder={dateField.placeholderText}
      invalid={invalid}
    />
  </DatePicker>
);

export default DateInput;
