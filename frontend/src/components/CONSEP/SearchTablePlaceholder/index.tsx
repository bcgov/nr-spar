import React from 'react';
import EmptySection from '../../EmptySection';
import './styles.scss';

type SearchTablePlaceholderProps = {
  description: string | React.ReactNode;
};

/** Shown in place of a search screen's results table until the first search. */
const SearchTablePlaceholder = ({ description }: SearchTablePlaceholderProps) => (
  <div className="consep-search-table-placeholder">
    <EmptySection
      pictogram="Summit"
      title="Nothing to show yet!"
      description={description}
    />
  </div>
);

export default SearchTablePlaceholder;
