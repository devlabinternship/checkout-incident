INSERT INTO products (sku, name, price)
SELECT 'GR-' || lpad(g::text, 4, '0'),
       (ARRAY['Organic milk 1L', 'Sourdough loaf', 'Free-range eggs x10', 'Greek yoghurt 500g', 'Basmati rice 2kg',
              'Olive oil 750ml', 'Tomatoes 1kg', 'Cucumbers 1kg', 'Chicken breast 1kg', 'Black tea 250g'])[1 + g % 10]
           || ' #' || g,
       round((0.8 + (g * 37 % 1500) / 100.0)::numeric, 2)
  FROM generate_series(1, 400) g;
