-- Add category_id to budget.budget_line_items
ALTER TABLE budget.budget_line_items
  ADD COLUMN category_id UUID REFERENCES category.categories(id);

-- Note: The existing 'category' column is a VARCHAR. We will keep it for now as a fallback/display name, 
-- but rely on category_id for canonical linking.
