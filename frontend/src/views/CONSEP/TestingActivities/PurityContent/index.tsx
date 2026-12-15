import React, { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router';
import { useMutation, useQuery } from '@tanstack/react-query';
import { AxiosError } from 'axios';
import {
  FlexGrid,
  Row,
  Column,
  TextArea,
  ComboBox,
  Button,
  InlineNotification,
  TextInput,
  Modal
} from '@carbon/react';
import {
  CheckmarkFilled,
  Calculator,
  Checkmark,
  CheckmarkOutline,
  Time,
  Add,
  TrashCan
} from '@carbon/icons-react';
import Breadcrumbs from '../../../../components/Breadcrumbs';
import PageTitle from '../../../../components/PageTitle';
import ActivitySummary from '../../../../components/CONSEP/ActivitySummary';
import StatusTag from '../../../../components/StatusTag';

import {
  TestingActivityType, ActivitySummaryType
} from '../../../../types/consep/TestingActivityType';
import ComboBoxEvent from '../../../../types/ComboBoxEvent';
import testingActivitiesAPI from '../../../../api-service/consep/testingActivitiesAPI';
import { getCodesByActivity } from '../../../../api-service/consep/testCodesAPI';
import { deleteImpurity, patchImpurities } from '../../../../api-service/consep/impuritiesAPI';
import { initReplicatesList } from '../../../../utils/TestActivitiesUtils';
import ROUTES from '../../../../routes/constants';
import { calculateAverage } from '../../../../api-service/moistureContentAPI';

import ActivityResult from '../ActivityResult';
import ActivityDateField from '../ActivityDateField';
import ButtonGroup from '../ButtonGroup';
import {
  ImpurityDisplayType, ImpurityPayload, SingleImpurityType
} from './definitions';
import { impuritiesPerReplicate, purityReplicatesChecker } from './utils';
import {
  fieldsConfig, actionModalOptions, COMPLETE, ACCEPT
} from './constants';
import useTestAutosave from '../hooks/useTestAutosave';
import isEditConflict from '../hooks/isEditConflict';
import SaveStatus from '../../../../components/CONSEP/SaveStatus';
import EditConflictBanner from '../../../../components/CONSEP/EditConflictBanner';

import './styles.scss';

const PurityContent = () => {
  const navigate = useNavigate();
  const { riaKey } = useParams();

  const [testActivity, setTestActivity] = useState<TestingActivityType>();
  const [seedlotNumber, setSeedlotNumber] = useState<string>('');
  const [activitySummary, setActivitySummary] = useState<ActivitySummaryType>();
  const [alert, setAlert] = useState<{ isSuccess: boolean; message: string } | null>(null);
  const [impurities, setImpurities] = useState<ImpurityDisplayType>({});
  const [isModalOpen, setModalOpen] = useState(false);
  const [modalType, setModalType] = useState<'complete' | 'accept'>(COMPLETE);
  const [validationErrors, setValidationErrors] = useState<Record<string, string>>({});

  const tableBodyRef = useRef<HTMLTableSectionElement>(null);

  // Any non-zero indicator counts: SPAR writes 1, legacy CONSEP wrote -1. Once completed
  // or accepted, nothing on the page is editable (#2784).
  const isCompleted = !!testActivity?.testCompleteInd;
  const isAccepted = !!testActivity?.acceptResult;
  const isLocked = isCompleted || isAccepted;

  const {
    activityRecord, updateActivityRecord, replicates, setReplicates, setReplicatesBlocked,
    hydrate, saveNow, saveStatus, isDateRangeValid, isConflict, isActivityMutationRunning, requireReload,
    runActivityMutation, clearConflict
  } = useTestAutosave('purityTest', riaKey, !isLocked);

  const testActivityQuery = useQuery({
    queryKey: ['riaKey', riaKey],
    queryFn: () => testingActivitiesAPI('purityTest', 'getDataByRiaKey', { riaKey }),
    refetchOnMount: true
  });

  const impurityCodesQuery = useQuery({
    queryKey: ['impurityCodes'],
    queryFn: () => getCodesByActivity('DEBRIS_TYPE_CD')
  });

  const updateImpuritiesMutation = useMutation({
    mutationFn: (impurityPayload: ImpurityPayload[]) => runActivityMutation(
      (version) => patchImpurities(riaKey || '', impurityPayload, version)
    ),
    onSuccess: (updatedImpurities) => {
      setImpurities(impuritiesPerReplicate(updatedImpurities));
    },
    onError: (error: AxiosError) => {
      if (isEditConflict(error)) return;
      setAlert({
        isSuccess: false,
        message: `Failed to update activity record: ${error.message}`
      });
    }
  });

  const deleteImpuritiesMutation = useMutation({
    mutationFn: (
      { replicateNumber, debrisRank }: { replicateNumber: string; debrisRank: string }
    ) => runActivityMutation(
      (version) => deleteImpurity(riaKey || '', replicateNumber, debrisRank, version)
    ),
    onSuccess: (updatedImpurities) => {
      setImpurities(impuritiesPerReplicate(updatedImpurities));
    },
    onError: (error: AxiosError) => {
      if (isEditConflict(error)) return;
      setAlert({
        isSuccess: false,
        message: `Failed to update activity record: ${error.message}`
      });
    }
  });

  const validateTest = useMutation({
    mutationFn: () => testingActivitiesAPI(
      'purityTest',
      'validateTestResult',
      { riaKey }
    ),
    onSuccess: () => {
      const testActivityData: TestingActivityType = {
        ...testActivity!,
        testCompleteInd: 1,
        sampleDesc: testActivity?.sampleDesc || '',
        moistureStatus: testActivity?.moistureStatus || '',
        moisturePct: testActivity?.moisturePct || 0,
        acceptResult: testActivity?.acceptResult || 0,
        requestId: testActivity?.requestId || '',
        seedlotNumber: testActivity?.seedlotNumber || '',
        familyLotNumber: testActivity?.familyLotNumber || '',
        geneticClassCode: testActivity?.geneticClassCode || '',
        vegetationCode: testActivity?.vegetationCode || '',
        activityType: testActivity?.activityType || '',
        replicatesList: testActivity?.replicatesList || []
      };
      setTestActivity(testActivityData);
      setAlert({ isSuccess: true, message: 'Test validated successfully' });
      setTimeout(() => {
        setAlert(null);
      }, 3000);
    },
    onError: (error) => {
      setAlert({
        isSuccess: false,
        message: `Failed to validate test: ${(error as AxiosError).message}`
      });
    }
  });

  const acceptTest = useMutation({
    mutationFn: () => testingActivitiesAPI(
      'purityTest',
      'acceptResult',
      { riaKey }
    ),
    onSuccess: () => {
      const testActivityData: TestingActivityType = {
        ...testActivity!,
        acceptResult: 1
      };
      setTestActivity(testActivityData);
      setAlert({ isSuccess: true, message: 'Test accepted successfully' });
      setTimeout(() => {
        setAlert(null);
      }, 3000);
    },
    onError: (error) => {
      setAlert({
        isSuccess: false,
        message: `Failed to accept test: ${(error as AxiosError).message}`
      });
    }
  });

  const averageTest = useMutation({
    mutationFn: (values: number[]) => calculateAverage(riaKey ?? '', values),
    onSuccess: (data) => {
      const testActivityData: TestingActivityType = {
        ...testActivity!,
        moisturePct: data.data
      };
      setTestActivity(testActivityData);
    },
    onError: (error: AxiosError) => {
      setAlert({
        isSuccess: false,
        message: `Failed to calculate average: ${error.message}`
      });
    }
  });

  useEffect(() => {
    if (!riaKey) {
      navigate(ROUTES.FOUR_OH_FOUR);
    }
  }, [riaKey]);

  useEffect(() => {
    if (
      testActivityQuery.isFetched
      && testActivityQuery.status === 'error'
      && (testActivityQuery.error as AxiosError).response?.status === 404
    ) {
      navigate(ROUTES.FOUR_OH_FOUR);
    } else if (testActivityQuery.data) {
      setTestActivity(testActivityQuery.data);
      setSeedlotNumber(testActivityQuery.data.seedlotNumber);
      if (testActivityQuery.data.debrisList) {
        setImpurities(impuritiesPerReplicate(testActivityQuery.data.debrisList));
      }
    }
  // `data` too: a Reload after a conflict keeps the status but brings new test state.
  }, [testActivityQuery.status, testActivityQuery.isFetched, testActivityQuery.data]);

  useEffect(() => {
    if (testActivity) {
      setActivitySummary(
        {
          activity: testActivity.activityType,
          seedlotNumber,
          familyLotNumber: testActivity.familyLotNumber,
          requestId: testActivity.requestId,
          speciesAndClass: `${testActivity.vegetationCode} | ${testActivity.geneticClassCode}`,
          testResult: testActivity.moisturePct?.toString()
        }
      );
    }
  }, [testActivity]);

  // Hydrate from query cache only (initial load and Reload); local setTestActivity must not
  // reset the activity record or the table replicates.
  useEffect(() => {
    const { data } = testActivityQuery;
    if (!data) {
      return;
    }
    hydrate(
      data,
      data.replicatesList?.length ? data.replicatesList : initReplicatesList(riaKey ?? '', 2)
    );
  }, [testActivityQuery.data, riaKey]);

  const handleAlert = (isSuccess: boolean, message: string) => {
    setAlert({ isSuccess, message });
    setTimeout(
      () => {
        setAlert(null);
      },
      3000
    );
  };

  const handleReloadOnConflict = async () => {
    const result = await testActivityQuery.refetch();
    if (result.status === 'success') {
      clearConflict();
    }
  };

  const createBreadcrumbItems = () => {
    const crumbsList = [];
    crumbsList.push({ name: 'CONSEP', path: ROUTES.CONSEP_FAVOURITE_ACTIVITIES });
    crumbsList.push({ name: 'Testing activities search', path: ROUTES.TESTING_REQUESTS_REPORT });
    crumbsList.push({ name: 'Testing list', path: ROUTES.TESTING_ACTIVITIES_LIST });
    return crumbsList;
  };

  const addImpurity = (replicateNumber: number) => {
    let nextRank = 1;
    const replicateImpurities = impurities[replicateNumber] || [];

    if (replicateImpurities.length > 0) {
      const lastItem = replicateImpurities.at(-1);
      if (lastItem) {
        nextRank = lastItem.debrisRank + 1;
      }
    }

    const newImpurity = {
      debrisRank: nextRank,
      debrisCategory: ''
    };

    setImpurities((prev) => ({
      ...prev,
      [replicateNumber]: [...replicateImpurities, newImpurity]
    }));
  };

  const handleCalculateAverage = () => {
    if (tableBodyRef.current) {
      const cells = tableBodyRef.current.querySelectorAll('td[data-index="4"]');
      const acceptCells = tableBodyRef.current.querySelectorAll('td[data-index="5"]');
      const numbers = Array.from(cells).map((cell, index) => {
        const checkbox = acceptCells[index].querySelector('input[type="checkbox"]');
        if (checkbox instanceof HTMLInputElement && checkbox.checked) {
          const value = parseFloat(cell.textContent || '');
          return Number.isNaN(value) ? 0 : value;
        }
        return null;
      }).filter((num): num is number => num !== null);
      averageTest.mutate(numbers);
    } else {
      setAlert({
        isSuccess: false,
        message: 'Table body reference is not available'
      });
    }
  };

  const handleCompleteTestModal = () => {
    setModalType(COMPLETE);
    setModalOpen(true);
  };

  const handleAcceptTestModal = () => {
    setModalType(ACCEPT);
    setModalOpen(true);
  };

  const buttons = [
    {
      id: 'calculate-average',
      text: 'Calculate average',
      kind: 'primary',
      size: 'lg',
      icon: Calculator,
      disabled: isConflict,
      action: handleCalculateAverage
    },
    {
      id: 'complete-test',
      text: 'Complete test',
      kind: 'tertiary',
      size: 'lg',
      icon: Checkmark,
      disabled: isLocked || isConflict,
      action: handleCompleteTestModal
    },
    {
      id: 'accept-test',
      text: 'Accept test',
      kind: 'tertiary',
      size: 'lg',
      icon: CheckmarkOutline,
      disabled: isAccepted || !isCompleted || isConflict,
      action: handleAcceptTestModal
    },
    {
      id: 'test-history',
      text: 'Test history',
      kind: 'tertiary',
      size: 'lg',
      icon: Time
    }
  ];

  const {
    data: impurityCodes,
    isPending: isImpurityCodesPending,
    isError: isImpurityCodesError
  } = impurityCodesQuery;

  const impurityPerReplicate = (impurity: SingleImpurityType, replicateNumber: number) => (
    <Row key={`impurity-${replicateNumber}-${impurity.debrisRank}`} className="consep-impurity-content">
      <Column sm={2} md={2} lg={2} xlg={2}>
        <TextInput
          id={`impurity-rank-${impurity.debrisRank}-${impurity.debrisCategory}`}
          className="debris-rank-input"
          labelText={impurity.debrisRank === 1 ? 'Rank' : ''}
          disabled
          type="number"
          value={impurity.debrisRank}
          readOnly
        />
      </Column>
      <Column sm={4} md={4} lg={8} xlg={8} className="debris-type-column">
        <ComboBox
          className="consep-impurity-combobox"
          id={`impurity-${impurity.debrisRank}-${impurity.debrisCategory}`}
          name={fieldsConfig.impuritySection.secondaryfieldName}
          items={impurityCodes ?? []}
          placeholder={(() => {
            if (isImpurityCodesPending) return 'Loading debris types...';
            if (isImpurityCodesError) return 'Failed to load debris types';
            return fieldsConfig.impuritySection.placeholder;
          })()}
          titleText={
            impurity.debrisRank === 1
              ? fieldsConfig.impuritySection.secondaryfieldName
              : ''
          }
          value={impurity.debrisCategory}
          disabled={
            isLocked || isConflict || isActivityMutationRunning
            || isImpurityCodesPending || isImpurityCodesError
          }
          onChange={(e: ComboBoxEvent) => {
            const { selectedItem } = e;
            if (!selectedItem) {
              return;
            }

            updateImpuritiesMutation.mutate([
              {
                replicateNumber,
                debrisRank: impurity.debrisRank,
                debrisTypeCode: selectedItem
              }
            ]);
          }}
        />

      </Column>
      <Column className="consep-impurity-content-remove" sm={1} md={1} lg={2} xlg={2}>
        <Button
          kind="danger--tertiary"
          hasIconOnly
          size="md"
          onClick={() => deleteImpuritiesMutation.mutate(
            {
              replicateNumber: replicateNumber.toString(),
              debrisRank: impurity.debrisRank.toString()
            }
          )}
          renderIcon={TrashCan}
          iconDescription="Remove impurity"
          disabled={isLocked || isConflict || isActivityMutationRunning}
        />
      </Column>
    </Row>
  );

  const impuritySection = () => (
    replicates.map((replicate) => {
      const { replicateNumber } = replicate;
      return (
        <Column
          sm={4}
          md={4}
          lg={8}
          xlg={8}
          className="consep-section-title"
          key={`impurities-for-rep-${replicateNumber}`}
        >
          <h5>
            {`Replicate ${replicateNumber}`}
          </h5>
          {
            Object.keys(impurities)
            && Object.keys(impurities).length > 0
            && impurities[replicateNumber]
            && impurities[replicateNumber].sort((a, b) => a.debrisRank - b.debrisRank).map(
              (impurity) => impurityPerReplicate(impurity, replicateNumber)
            )
          }
          <div className="consep-impurity-button">
            {
              Object.keys(impurities)
              && Object.keys(impurities).length > 0
              && impurities[replicateNumber]
              && impurities[replicateNumber].length >= 10
                ? (
                  <InlineNotification
                    lowContrast
                    kind="error"
                    title="Error"
                    role="alert"
                    subtitle="You can only add up to 10 impurities for each replicate."
                  />
                )
                : (
                  <Button
                    size="md"
                    kind="tertiary"
                    renderIcon={Add}
                    disabled={isLocked || isConflict || isActivityMutationRunning}
                    onClick={() => addImpurity(replicateNumber)}
                  >
                    {fieldsConfig.impuritySection.buttonText}
                  </Button>
                )
            }
          </div>
        </Column>
      );
    })
  );

  return (
    <FlexGrid className="consep-purity-content">
      {isConflict && <EditConflictBanner onReload={handleReloadOnConflict} />}
      {
        alert?.message
        && (
          <InlineNotification
            lowContrast
            className="consep-purity-content-alert"
            kind={alert?.isSuccess ? 'success' : 'error'}
            title={alert?.isSuccess ? 'Success' : 'Error'}
            subtitle={alert?.message}
          />
        )
      }
      <Modal
        className="action-modal"
        modalLabel={actionModalOptions[modalType].modalLabel}
        modalHeading={actionModalOptions[modalType].modalHeading}
        primaryButtonText={actionModalOptions[modalType].primaryButtonText}
        secondaryButtonText={actionModalOptions[modalType].secondaryButtonText}
        open={isModalOpen}
        onRequestClose={() => {
          setModalOpen(false);
        }}
        onRequestSubmit={async () => {
          setModalOpen(false);
          if (isConflict) return;
          if (modalType === COMPLETE) {
            const errors = purityReplicatesChecker(replicates);

            if (Object.keys(errors).length > 0) {
              setValidationErrors(errors);
            } else if (await saveNow()) {
              // Completion validates what is stored, so pending edits must land first.
              validateTest.mutate();
            } else {
              setAlert({ isSuccess: false, message: 'Your latest changes could not be saved. Fix them, then complete the test.' });
            }
          } else if (modalType === ACCEPT) {
            acceptTest.mutate();
          }
        }}
        size="sm"
        danger
      />
      <Row className="consep-purity-content-breadcrumb">
        <Breadcrumbs crumbs={createBreadcrumbItems()} />
      </Row>
      <Row className="consep-purity-content-title">
        <PageTitle
          title={`${fieldsConfig.titleSection.title} ${
            !seedlotNumber || seedlotNumber === '00000'
              ? testActivity?.familyLotNumber
              : seedlotNumber
          }`}
        />
        <>
          {
            isCompleted
              ? (
                <StatusTag type="Completed" renderIcon={CheckmarkFilled} />
              )
              : null
          }
          {
            isAccepted
              ? (
                <StatusTag type="Accepted" renderIcon={CheckmarkFilled} />
              )
              : null
          }
        </>
        <SaveStatus
          status={saveStatus}
          onRetry={saveNow}
          onReload={handleReloadOnConflict}
          compactConflict
        />
      </Row>
      <Row className="consep-purity-content-activity-summary">
        <ActivitySummary
          item={activitySummary}
          isFetching={testActivityQuery.isFetching}
        />
      </Row>
      <Row className="consep-purity-content-activity-result">
        <ActivityResult
          replicateType="purityTest"
          replicatesData={replicates}
          riaKey={Number(riaKey)}
          isEditable={!isLocked && !isConflict && !isActivityMutationRunning}
          initValidationErrors={validationErrors}
          updateReplicates={setReplicates}
          setAlert={handleAlert}
          tableBodyRef={tableBodyRef}
          onSaveBlockedChange={setReplicatesBlocked}
          runActivityMutation={runActivityMutation}
          requireReload={requireReload}
          hideActions
        />
      </Row>
      <Row className="consep-purity-content-date-picker">
        <Column sm={2} md={2} lg={5} xlg={5}>
          <ActivityDateField
            id="purity-content-start-date-picker"
            config={fieldsConfig.startDate}
            value={activityRecord?.actualBeginDateTime}
            invalid={!isDateRangeValid}
            disabled={isLocked || isConflict}
            onChange={(value) => updateActivityRecord({ actualBeginDateTime: value })}
          />
        </Column>
        <Column sm={2} md={2} lg={5} xlg={5}>
          <ActivityDateField
            id="purity-content-end-date-picker"
            config={fieldsConfig.endDate}
            value={activityRecord?.actualEndDateTime}
            invalid={!isDateRangeValid}
            disabled={isLocked || isConflict}
            onChange={(value) => updateActivityRecord({ actualEndDateTime: value })}
          />
        </Column>
        <Column sm={2} md={2} lg={5} xlg={5}>
          <ComboBox
            className="category-combobox"
            disabled={isLocked || isConflict}
            id="purity-content-category"
            name="category"
            items={fieldsConfig.category.options}
            placeholder={fieldsConfig.category.placeholder}
            titleText={fieldsConfig.category.title}
            invalidText={fieldsConfig.category.invalid}
            value={
              activityRecord?.testCategoryCode ?? 'QA'
            }
            onChange={(e: { selectedItem: string }) => {
              updateActivityRecord({
                testCategoryCode: e.selectedItem
              });
            }}
          />
        </Column>
      </Row>
      <Row className="consep-impurity-title">
        <Column className="consep-section-title">
          <h4>{fieldsConfig.impuritySection.title}</h4>
        </Column>
      </Row>
      <Row className="consep-purity-content-replicate">
        {
          impuritySection()
        }
      </Row>
      <Row className="consep-purity-content-comments">
        <Column sm={4} md={4} lg={10} xlg={10}>
          <TextArea
            id="purity-content-comments"
            name={fieldsConfig.comments.name}
            labelText={fieldsConfig.comments.labelText}
            placeholder={fieldsConfig.comments.placeholder}
            rows={1}
            maxCount={500}
            enableCounter
            disabled={isLocked || isConflict}
            value={activityRecord?.riaComment || ''}
            onChange={(e: { target: { value: string } }) => {
              updateActivityRecord({
                riaComment: e.target.value
              });
            }}
          />
        </Column>
      </Row>
      <ButtonGroup buttons={buttons} />
    </FlexGrid>
  );
};

export default PurityContent;
