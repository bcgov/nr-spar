/**
 * Helpers shared by the CONSEP search screens (testing activities, CSP requests, ...).
 */
import axios from 'axios';
import { mkConfig, generateCsv, download } from 'export-to-csv';

export const DATE_FORMAT = 'Y/m/d';

export const dateField = {
  placeholderText: 'yyyy/mm/dd',
  helperText: 'year/month/day',
  get minStartDate() {
    const today = new Date();
    return new Date(today.getFullYear() - 300, today.getMonth(), today.getDate());
  },
  get maxEndDate() {
    const today = new Date();
    return new Date(today.getFullYear() + 300, today.getMonth(), today.getDate());
  },
  get todayDate() {
    const today = new Date();
    const localDate = new Date(today.getFullYear(), today.getMonth(), today.getDate());
    return localDate;
  }
};

export type ValidationErrorType = {
  error: boolean;
  errorMessage: string;
};

export const initialErrorValue: ValidationErrorType = {
  error: false,
  errorMessage: ''
};

export const formatDateCell = (value: string | null) => {
  if (!value) return '';

  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';

  const year = date.getFullYear();
  const month = (date.getMonth() + 1).toString().padStart(2, '0');
  const day = date.getDate().toString().padStart(2, '0');

  return `${year}-${month}-${day}`;
};

/** `YYYY-MM-DD` -> local Date at midnight, for date picker values. */
export const toDate = (value?: string) => (value ? new Date(`${value}T00:00:00`) : undefined);

/** Date picker selection -> `YYYY-MM-DD`, or undefined when cleared. */
export const toIsoDate = (raw?: string | Date): string | undefined => {
  if (!raw) return undefined;
  if (typeof raw === 'string') return raw;
  return raw.toISOString().slice(0, 10);
};

export const toSelectedItemString = (v?: string | null) => (v ?? null);

export const toInputValue = (
  v: string | number | undefined | null
) => (v === undefined || v === null ? '' : String(v));

/** Aligns a material-react-table column's header and body cells. */
export const tableCellProps = (alignment: 'left' | 'right' | 'center' = 'right') => ({
  muiTableHeadCellProps: {
    align: alignment
  },
  muiTableBodyCellProps: {
    align: alignment
  }
});

/** Sets a search form field, or removes it when the value is null or undefined. */
export const updateSearchParams = <T extends object, K extends keyof T>(
  prev: T,
  key: K,
  value: T[K] | null | undefined
): T => {
  const updated = { ...prev };

  if (value != null) {
    updated[key] = value;
  } else {
    delete updated[key];
  }

  return updated;
};

/** A readable message from an API error, falling back to 'Unknown error'. */
export const getErrorMessage = (error: unknown) => {
  if (axios.isAxiosError(error)) {
    const responseData = error.response?.data as { message?: unknown } | undefined;
    if (typeof responseData?.message === 'string' && responseData.message) {
      return responseData.message;
    }
  }

  if (error instanceof Error && error.message) {
    return error.message;
  }

  if (typeof error === 'string' && error) {
    return error;
  }

  return 'Unknown error';
};

/** Seedlot numbers are 5 digits; family lots (starting with F) are left alone. */
export const padSeedlotNumber = (value: string): string => {
  if (/^f/i.test(value)) {
    return value;
  }

  if (!/^\d+$/.test(value)) {
    return value;
  }

  return value.padStart(5, '0');
};

/** Request years are 4 digits between 1900 and 9999; blank is valid. */
export const validateRequestYear = (value: string): ValidationErrorType => {
  if (value === '') return initialErrorValue;
  if (!/^\d{4}$/.test(value)) {
    return { error: true, errorMessage: 'Year must be a 4-digit number' };
  }
  const year = parseInt(value, 10);
  if (year < 1900 || year > 9999) {
    return { error: true, errorMessage: 'Year must be between 1900 and 9999' };
  }
  return initialErrorValue;
};

/** True when any field (or any entry of a list field) of a screen's validation state is in error. */
export const hasValidationErrors = (
  validation: Record<string, ValidationErrorType | ValidationErrorType[]>
): boolean => (
  Object.values(validation).some(
    (field) => (Array.isArray(field) ? field.some((f) => f.error) : field.error)
  )
);

/** How one column is written to a CSV export: its header and its value for a row. */
export type ExportColumn<T> = {
  header: string;
  value: (row: T) => string | number | null;
};

/**
 * Downloads search results as CSV. Columns the user has hidden in the table
 * (remembered under `columnVisibilityLocalStorageKey`) are left out.
 */
export const exportSearchResultsCsv = <T>(
  rows: T[],
  exportColumns: Record<string, ExportColumn<T>>,
  columnVisibilityLocalStorageKey: string,
  filenamePrefix: string
) => {
  const csvConfig = mkConfig({
    fieldSeparator: ',',
    decimalSeparator: '.',
    useKeysAsHeaders: true,
    filename: `${filenamePrefix}_${new Date().toISOString().split('T')[0]}`
  });

  const visibilityConfig: Record<string, boolean> = JSON.parse(
    localStorage.getItem(columnVisibilityLocalStorageKey) || '{}'
  );

  const formattedContent = rows.map((row) => {
    const out: Record<string, string | number | null> = {};
    Object.entries(exportColumns).forEach(([key, column]) => {
      if (visibilityConfig[key] === false) return;
      out[column.header] = column.value(row);
    });
    return out;
  });

  download(csvConfig)(generateCsv(csvConfig)(formattedContent));
};
