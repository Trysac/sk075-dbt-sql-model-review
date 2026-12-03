-- inert sample, never executed
select order_id, customer_id
from {{ source('shop', 'orders') }}
