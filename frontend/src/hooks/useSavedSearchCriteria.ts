import { useCallback, useEffect, useRef } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';

import { getSearchCriteria, setSearchCriteria } from '../api-service/consep/searchCriteriaAPI';
import { getErrorMessage } from '../utils/ConsepSearchUtils';

type UseSavedSearchCriteriaArgs<T> = {
  /** Identifies the screen, e.g. `CONSEP_TESTING_ACTIVITIES_SEARCH`. */
  pageId: string;
  /** Receives the saved criteria once, unless the user has already started editing. */
  onLoad: (criteria: T) => void;
  onSaved?: () => void;
  onSaveError: (message: string) => void;
};

/**
 * Loads a search screen's saved criteria once on open and saves them on request.
 *
 * Call `markUserEdited` whenever the user changes a filter, so a late response never
 * overwrites what they typed. `loadError` is set when the saved criteria could not be read.
 */
const useSavedSearchCriteria = <T extends object>({
  pageId,
  onLoad,
  onSaved,
  onSaveError
}: UseSavedSearchCriteriaArgs<T>) => {
  const hydratedRef = useRef(false);
  const userEditedRef = useRef(false);

  const savedCriteriaQuery = useQuery({
    queryKey: ['search-criteria', pageId],
    queryFn: () => getSearchCriteria(pageId),
    staleTime: 0,
    retry: false,
    refetchOnWindowFocus: false
  });

  useEffect(() => {
    if (hydratedRef.current) return;
    if (!savedCriteriaQuery.isSuccess) return;

    // Mark hydration as complete on the first successful response, even if the
    // payload is empty, so a later refetch (e.g. on reconnect) does not re-run
    // hydration after the user has started editing.
    hydratedRef.current = true;
    if (userEditedRef.current) return;

    const saved = savedCriteriaQuery.data?.criteriaJson as T | undefined;
    if (!saved || Object.keys(saved).length === 0) return;

    onLoad(saved);
  }, [savedCriteriaQuery.isSuccess, savedCriteriaQuery.data, onLoad]);

  const saveCriteriaMutation = useMutation({
    mutationFn: (criteria: T) => (
      setSearchCriteria(pageId, criteria as Record<string, unknown>)
    ),
    onSuccess: () => onSaved?.(),
    onError: (error: unknown) => {
      onSaveError(`Failed to save search criteria: ${getErrorMessage(error)}`);
    }
  });

  /** True once the saved criteria have been applied (or found to be empty). */
  const isHydrated = useCallback(() => hydratedRef.current, []);

  const markUserEdited = useCallback(() => {
    userEditedRef.current = true;
  }, []);

  return {
    isHydrated,
    markUserEdited,
    loadError: savedCriteriaQuery.error
      ? `Failed to load saved search criteria: ${getErrorMessage(savedCriteriaQuery.error)}`
      : undefined,
    saveCriteria: (criteria: T) => saveCriteriaMutation.mutate(criteria),
    isSavingCriteria: saveCriteriaMutation.isPending
  };
};

export default useSavedSearchCriteria;
