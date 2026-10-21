-- =============================================================================
-- Migration: Hourly Billing Redesign — Per-VM Flat-Rate Pricing
-- Version  : V3__hourly_billing_per_vm_pricing.sql
-- Date     : 2026-09-27
-- =============================================================================
-- Tóm tắt thay đổi:
--   1. flavor           : Thêm cột price_per_hour (VND/giờ cho từng flavor)
--   2. vm_usage_session : Thêm cột price_per_hour (snapshot lúc VM bật)
--   3. hourly_billing_record : Thêm cột vm_count (số VM trong khung giờ)
--
-- Mô hình billing mới (giống OpenStack/DigitalOcean):
--   compute_cost = SUM(session.price_per_hour × active_seconds / 3600)
--   storage_cost = pricing_history.storage_gb_price_hour × total_disk_gb × hours
-- =============================================================================

-- 1. Thêm price_per_hour vào bảng flavor
ALTER TABLE `flavor`
    ADD COLUMN `price_per_hour` DECIMAL(19, 4) NOT NULL DEFAULT 0.0000
    COMMENT 'Giá VND/giờ flat-rate cho flavor này (per-VM billing)';

-- Cập nhật giá mặc định cho các flavor hiện có dựa trên cấu hình
-- Công thức ước tính: vcpu × 150 + ram × 100 + root_disk × 2 (theo giá cũ)
UPDATE `flavor`
SET `price_per_hour` = (vcpu * 150.0 + ram * 100.0 + root_disk * 2.0)
WHERE `price_per_hour` = 0.0000;

-- 2. Thêm price_per_hour vào bảng vm_usage_session (snapshot tại thời điểm VM bật)
ALTER TABLE `vm_usage_session`
    ADD COLUMN `price_per_hour` DECIMAL(19, 4) NOT NULL DEFAULT 0.0000
    COMMENT 'Snapshot giá VND/giờ của flavor tại thời điểm session bắt đầu';

-- Điền ngược dữ liệu cho các session hiện có (RUNNING) từ flavor tương ứng
UPDATE `vm_usage_session` vus
INNER JOIN `virtual_machine` vm ON vm.id = vus.vm_id
INNER JOIN `flavor` f ON f.vcpu = vm.vcpu AND f.ram = vm.ram AND f.root_disk = vm.root_disk
SET vus.price_per_hour = f.price_per_hour
WHERE vus.price_per_hour = 0.0000;

-- 3. Thêm vm_count vào bảng hourly_billing_record
ALTER TABLE `hourly_billing_record`
    ADD COLUMN `vm_count` INT NOT NULL DEFAULT 0
    COMMENT 'Số VM đã chạy trong khung giờ billing này';
