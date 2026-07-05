# Phase 2: Membership, Orders & Mock Payment

> **Execute with:** superpowers:subagent-driven-development

**Goal:** Membership plan query, order creation, mock payment callback with membership.extend logic, buy-one-get-one-free promotion engine.

**Architecture:** Same DDD layers. Payment abstracted behind PaymentProvider interface — MockPaymentProvider for dev, real SDKs later.

## Tasks

### Task 1: Domain — Membership, MembershipOrder, PromotionRule entities + repositories

Create:
- `acf-domain/.../domain/membership/model/Membership.java` — aggregate: userId, expireTime, status, extend(totalMonths) method (base = expireTime > now ? expireTime : now)
- `acf-domain/.../domain/membership/model/MembershipOrder.java` — aggregate: orderNo, userId, planCode, amount, paidMonths, giftMonths, status, payChannel, payTradeNo
- `acf-domain/.../domain/membership/model/PromotionRule.java` — entity: code, applicablePlanCode, giftMonths, validFrom, validTo, maxUsesPerUser, enabled; isActive() method
- `acf-domain/.../domain/membership/model/MembershipPlan.java` — value object: code, name, price, durationMonths
- `acf-domain/.../domain/membership/repository/MembershipRepository.java` — findByUserId, save
- `acf-domain/.../domain/membership/repository/MembershipOrderRepository.java` — findByOrderNo, findByPayTradeNo, save
- `acf-domain/.../domain/membership/repository/PromotionRuleRepository.java` — findByCode, findAllEnabled, countUserUses
- `acf-domain/.../domain/membership/service/PaymentProvider.java` — interface: createOrder(PayRequest), verifyCallback(params)
- Test: MembershipTest (extend logic: unexpired base=expireTime, expired base=now)

### Task 2: Infrastructure — MyBatis-Plus DOs, Mappers, RepositoryImpls

Create:
- `MembershipDO.java`, `MembershipOrderDO.java`, `PromotionRuleDO.java` (@TableName mappings)
- `MembershipMapper.java`, `MembershipOrderMapper.java`, `PromotionRuleMapper.java` (BaseMapper)
- `MembershipRepositoryImpl.java`, `MembershipOrderRepositoryImpl.java`, `PromotionRuleRepositoryImpl.java`
- `MockPaymentProvider.java` (implements PaymentProvider, generates fake payTradeNo, callback returns success)
- `PaymentMockController` (POST /api/pay/notify/mock — for dev testing, profile-gated to dev only)

### Task 3: Application — MembershipApplicationService

Create:
- `acf-application/.../application/membership/MembershipApplicationService.java`:
  - `getPlans()` → reads MembershipProperties from infrastructure
  - `createOrder(userId, planCode)` → validates plan exists, checks active promotion (isActive + user not exceeded), creates order (status=PENDING), calls PaymentProvider.createOrder(), returns order with pay params
  - `handlePaymentCallback(payTradeNo, payChannel)` → findByPayTradeNo (idempotent), return if already PAID, update order to PAID, call membership.extend(paidMonths + giftMonths), delete membership cache
  - `getMembership(userId)` → returns current membership status

### Task 4: Controller + DTOs + tests

Create:
- `MembershipController` — GET /api/membership/plans, POST /api/membership/orders, GET /api/membership/orders/{orderNo}, GET /api/membership/me
- DTOs: CreateOrderRequest (planCode), OrderVO, MembershipVO
- Integration tests using H2 (register → create order → mock pay → verify membership extended + promotion applied)
- Run all tests, commit