-- inert sample, never executed
{{ config(materialized='incremental') }}
select e.event_id from {{ ref('stg_events') }} e cross join {{ ref('stg_days') }} d
