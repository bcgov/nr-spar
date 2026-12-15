const isEditConflict = (error: unknown): boolean => {
  if (typeof error !== 'object' || error === null || !('response' in error)) return false;

  const { response } = error;
  if (typeof response !== 'object' || response === null || !('status' in response)
    || response.status !== 409) return false;

  if (!('data' in response) || typeof response.data !== 'object' || response.data === null
    || !('code' in response.data)) return true;

  return response.data.code === 'EDIT_CONFLICT';
};

export default isEditConflict;
