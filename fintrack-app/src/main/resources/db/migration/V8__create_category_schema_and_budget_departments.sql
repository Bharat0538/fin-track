-- 1. Create Category Schema
CREATE SCHEMA IF NOT EXISTS category;

-- Master category taxonomy (system + user-defined)
CREATE TABLE category.categories (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id        UUID,                                  -- NULL = system/global
    owner_type      VARCHAR(20),                           -- NULL | USER | ORGANIZATION
    name            VARCHAR(100) NOT NULL,
    slug            VARCHAR(100) NOT NULL,                 -- normalized: 'food-dining'
    parent_id       UUID REFERENCES category.categories(id),
    type            VARCHAR(20) NOT NULL,                  -- INCOME | EXPENSE | TRANSFER
    icon            VARCHAR(50),
    color           VARCHAR(7),
    is_system       BOOLEAN DEFAULT FALSE,
    is_active       BOOLEAN DEFAULT TRUE,
    display_order   INT DEFAULT 0,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(owner_id, slug)
);

-- System category seed data
INSERT INTO category.categories (id, name, slug, type, icon, color, is_system) VALUES
  -- EXPENSE categories
  (gen_random_uuid(), 'Food & Dining',      'food-dining',      'EXPENSE', 'utensils',      '#FF6B6B', true),
  (gen_random_uuid(), 'Transportation',     'transportation',   'EXPENSE', 'car',           '#4ECDC4', true),
  (gen_random_uuid(), 'Housing',            'housing',          'EXPENSE', 'home',          '#45B7D1', true),
  (gen_random_uuid(), 'Healthcare',         'healthcare',       'EXPENSE', 'heart',         '#96CEB4', true),
  (gen_random_uuid(), 'Entertainment',      'entertainment',    'EXPENSE', 'tv',            '#FFEAA7', true),
  (gen_random_uuid(), 'Shopping',           'shopping',         'EXPENSE', 'shopping-bag',  '#DDA0DD', true),
  (gen_random_uuid(), 'Travel',             'travel',           'EXPENSE', 'plane',         '#98D8C8', true),
  (gen_random_uuid(), 'Education',          'education',        'EXPENSE', 'book',          '#F7DC6F', true),
  (gen_random_uuid(), 'Business',           'business',         'EXPENSE', 'briefcase',     '#85C1E9', true),
  (gen_random_uuid(), 'Utilities',          'utilities',        'EXPENSE', 'zap',           '#A9DFBF', true),
  (gen_random_uuid(), 'Subscriptions',      'subscriptions',    'EXPENSE', 'refresh-cw',    '#F8C471', true),
  (gen_random_uuid(), 'Office Supplies',    'office-supplies',  'EXPENSE', 'paperclip',     '#AED6F1', true),
  (gen_random_uuid(), 'Meals & Entertain',  'meals-entertain',  'EXPENSE', 'coffee',        '#F1948A', true),
  -- INCOME categories
  (gen_random_uuid(), 'Salary',             'salary',           'INCOME',  'dollar-sign',   '#82E0AA', true),
  (gen_random_uuid(), 'Freelance',          'freelance',        'INCOME',  'code',          '#76D7C4', true),
  (gen_random_uuid(), 'Investment',         'investment',       'INCOME',  'trending-up',   '#85C1E9', true),
  (gen_random_uuid(), 'Other Income',       'other-income',     'INCOME',  'plus-circle',   '#D2B4DE', true);

-- Category aliases (handle synonyms: 'Food' → 'food-dining')
CREATE TABLE category.category_aliases (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES category.categories(id),
    alias       VARCHAR(100) NOT NULL,
    alias_slug  VARCHAR(100) NOT NULL,
    created_at  TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(alias_slug)
);

INSERT INTO category.category_aliases (category_id, alias, alias_slug) VALUES
  ((SELECT id FROM category.categories WHERE slug='food-dining'), 'Food', 'food'),
  ((SELECT id FROM category.categories WHERE slug='food-dining'), 'Dining', 'dining'),
  ((SELECT id FROM category.categories WHERE slug='food-dining'), 'Restaurants', 'restaurants'),
  ((SELECT id FROM category.categories WHERE slug='transportation'), 'Transport', 'transport'),
  ((SELECT id FROM category.categories WHERE slug='transportation'), 'Commute', 'commute');

-- 2. Update Expense Schema
-- Add category_id to expense.expenses (nullable for migration period)
ALTER TABLE expense.expenses
  ADD COLUMN category_id UUID REFERENCES category.categories(id);

-- Backfill via alias matching
UPDATE expense.expenses e
SET category_id = ca.category_id
FROM category.category_aliases ca
WHERE LOWER(e.category) = ca.alias_slug;

-- Backfill direct slug matches
UPDATE expense.expenses e
SET category_id = c.id
FROM category.categories c
WHERE e.category_id IS NULL
  AND LOWER(REPLACE(e.category, ' ', '-')) = c.slug;

-- 3. Update Budget Ownership Model
-- Add ownership_type to budget.budgets
ALTER TABLE budget.budgets
  ADD COLUMN ownership_type VARCHAR(20) DEFAULT 'PERSONAL';
  -- PERSONAL | TEAM | DEPARTMENT | ORGANIZATION

-- Add department support
CREATE TABLE budget.departments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id      UUID NOT NULL,
    name        VARCHAR(255) NOT NULL,
    head_user_id UUID,
    parent_id   UUID REFERENCES budget.departments(id),
    created_at  TIMESTAMPTZ DEFAULT NOW()
);

ALTER TABLE budget.budgets
  ADD COLUMN department_id UUID REFERENCES budget.departments(id);

-- 4. Update Subscription Model for Recurring Detections
ALTER TABLE subscription.subscriptions
  ADD COLUMN source_pattern_id UUID,
  ADD COLUMN converted_from_detection BOOLEAN DEFAULT FALSE;
