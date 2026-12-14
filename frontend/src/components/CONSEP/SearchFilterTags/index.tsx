import React, { useState } from 'react';
import {
  Button, Column, Row, Tag
} from '@carbon/react';

import './styles.scss';

export type SearchFilterTag = {
  key: string;
  label: string;
  value: string;
  onClose: () => void;
};

type SearchFilterTagsProps = {
  tags: SearchFilterTag[];
  hasSearchCriteria: boolean;
  onClearFilters: () => void;
};

/**
 * One removable tag per active filter, with "Clear filters" and a toggle to hide
 * or show the tags.
 */
const SearchFilterTags = ({ tags, hasSearchCriteria, onClearFilters }: SearchFilterTagsProps) => {
  const [showFilterTags, setShowFilterTags] = useState(true);

  return (
    <Row className="consep-search-filter-tags">
      <Column>
        {showFilterTags && tags.map((tag) => (
          <Tag
            key={tag.key}
            type="blue"
            filter
            onClose={tag.onClose}
          >
            {tag.label}
            {': '}
            {tag.value}
          </Tag>
        ))}
        {(hasSearchCriteria || !showFilterTags) && (
          <span className="filter-tags-actions">
            {hasSearchCriteria && (
              <Button
                kind="ghost"
                size="sm"
                onClick={() => {
                  setShowFilterTags(true);
                  onClearFilters();
                }}
              >
                Clear filters
              </Button>
            )}
            {(tags.length > 0 || !showFilterTags) && (
              <Button
                kind="ghost"
                size="sm"
                onClick={() => setShowFilterTags((prev) => !prev)}
              >
                {showFilterTags ? 'Hide filters' : 'Show filters'}
              </Button>
            )}
          </span>
        )}
      </Column>
    </Row>
  );
};

export default SearchFilterTags;
