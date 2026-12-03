-- inert sample, never executed
{{ config(materialized='incremental', unique_key='order_id') }}
select o.order_id, o.customer_id
from {{ ref('stg_orders') }} o
{% if is_incremental() %}
where o.order_id > 0
{% endif %}
