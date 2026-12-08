import React from 'react';
import { useQueries, useQueryClient } from '@tanstack/react-query';
import {
  Button,
  TableHead,
  TableRow,
  Table,
  TableHeader,
  TableBody,
  TableCell,
  TableToolbarSearch
} from '@carbon/react';

import StatusTag from '../StatusTag';
import { getForestClientByNumberOrAcronym } from '../../api-service/forestClientsAPI';
import { SeedlotDisplayType } from '../../types/SeedlotType';
import { ForestClientType } from '../../types/ForestClientTypes/ForestClientType';
import ROUTES from '../../routes/constants';
import { THREE_HALF_HOURS, THREE_HOURS } from '../../config/TimeUnits';
import { addParamToPath } from '../../utils/PathUtils';

import { ExclusiveAdminRows, HeaderConfig, TableText } from './constants';
import { HeaderObj, SeedlotDataTableProps } from './definitions';

const SeedlotDataTable = (
  {
    seedlotData,
    navigate,
    isSortable,
    showSearch,
    showPagination,
    tablePagination,
    isTscAdmin,
    sortColumn,
    sortDirection,
    onSort,
    searchValue,
    onSearchChange,
    onSearchSubmit,
    isSearching,
    searchFailed,
    onRetry
  }: SeedlotDataTableProps
) => {
  const visibleHeaders = HeaderConfig.filter(
    (header) => (isTscAdmin ? true : !ExclusiveAdminRows.includes(header.id))
  );

  const uniqueAgencies = Array.from(new Set(seedlotData.map((seedlot) => seedlot.applicantAgency)));

  const clientDataQuery = useQueries({
    queries: uniqueAgencies.map((applicantAgency) => ({
      queryKey: ['forest-clients', applicantAgency],
      queryFn: () => getForestClientByNumberOrAcronym(applicantAgency),
      enabled: isTscAdmin,
      staleTime: THREE_HOURS,
      gcTime: THREE_HALF_HOURS
    }))
  });

  const qc = useQueryClient();

  const displayTableData = (seedlot: SeedlotDisplayType, curHeader: HeaderObj) => {
    if (curHeader.id === 'applicantAgency' && clientDataQuery && clientDataQuery.every((client) => client.isSuccess)) {
      const clientData: ForestClientType | undefined = qc.getQueryData(['forest-clients', seedlot.applicantAgency]);
      return clientData?.clientName || seedlot[curHeader.id];
    }
    return seedlot[curHeader.id];
  };

  return (
    <>
      {
        showSearch
          ? (
            <TableToolbarSearch
              className={isTscAdmin ? 'tsc-admin-background' : ''}
              persistent
              placeholder={TableText.searchPlaceholder}
              defaultValue={searchValue}
              onChange={
                (a: React.ChangeEvent<HTMLInputElement> | '') => onSearchChange(
                  a ? a.target.value : ''
                )
              }
              onKeyDown={
                (e: React.KeyboardEvent<HTMLInputElement>) => {
                  if (e.key === 'Enter') onSearchSubmit(e.currentTarget.value);
                }
              }
            />
          )
          : null
      }
      <Table
        size="lg"
        useZebraStyles
        className="seedlot-data-table"
        aria-busy={isSearching ?? false}
      >
        <TableHead>
          <TableRow>
            {
              visibleHeaders.map((header) => (
                <TableHeader
                  key={header.id}
                  id={`seedlot-table-header-${header.id}`}
                  isSortable={isSortable}
                  isSortHeader={sortColumn === header.id}
                  onClick={() => onSort(header.id)}
                  sortDirection={sortDirection}
                >
                  {header.label}
                </TableHeader>
              ))
            }
          </TableRow>
        </TableHead>
        <TableBody>
          {
            searchFailed
              ? (
                <TableRow>
                  <TableCell colSpan={visibleHeaders.length} id="seedlot-table-search-error">
                    {TableText.searchError}
                    {' '}
                    <Button kind="ghost" size="sm" onClick={onRetry}>
                      {TableText.retryLabel}
                    </Button>
                  </TableCell>
                </TableRow>
              )
              : null
          }
          {
            !searchFailed && seedlotData.length === 0
              ? (
                <TableRow>
                  <TableCell colSpan={visibleHeaders.length} id="seedlot-table-no-match">
                    {TableText.noSearchMatch}
                  </TableCell>
                </TableRow>
              )
              : null
          }
          {
            seedlotData.map((seedlot) => (
              <TableRow
                id={`seedlot-table-row-${seedlot.seedlotNumber}`}
                key={seedlot.seedlotNumber}
                onClick={() => navigate(addParamToPath(ROUTES.SEEDLOT_DETAILS, seedlot.seedlotNumber ?? ''))}
              >
                {
                  visibleHeaders.map((header) => (
                    <TableCell
                      id={`seedlot-table-cell-${seedlot.seedlotNumber}-${header.id}`}
                      key={header.id}
                    >
                      {
                        header.id === 'seedlotStatus'
                          ? <StatusTag type={seedlot.seedlotStatus} />
                          : displayTableData(seedlot, header)
                      }
                    </TableCell>
                  ))
                }
              </TableRow>
            ))
          }
        </TableBody>
      </Table>
      {
        showPagination
          ? tablePagination
          : null
      }
    </>
  );
};

export default SeedlotDataTable;
