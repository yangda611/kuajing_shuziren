# Phase 3: Admin Management

> **Execute with:** superpowers:subagent-driven-development

**Goal:** Admin API for user list, order list, promotion CRUD, manual membership adjustment.

## Task 1: AdminApplicationService

Create `acf-application/.../application/admin/AdminApplicationService.java`:
- `listUsers(page, size, status, phone)` → paginated user list
- `adjustMembership(userId, totalMonths)` → manual extend
- `listOrders(page, size, status)` → paginated order list
- `listPromotions()` → all promotions
- `createPromotion(...)` / `updatePromotion(...)` / `disablePromotion(code)`

## Task 2: AdminController + tests

Create `acf-app/.../interfaces/admin/AdminController.java`:
- `GET /api/admin/users?page=&size=&status=&phone=`
- `PUT /api/admin/users/{userId}/membership` (body: totalMonths)
- `GET /api/admin/orders?page=&size=&status=`
- `GET /api/admin/promotions`
- `POST /api/admin/promotions`
- `POST /api/admin/promotions/{code}/disable`

Requires JWT with admin role. For now, any authenticated user can access admin. Later add role check.

DTOs: UserPageRequest, AdjustMembershipRequest, PromotionRequest, UserVO (admin version with membership info)

Integration tests with H2.
