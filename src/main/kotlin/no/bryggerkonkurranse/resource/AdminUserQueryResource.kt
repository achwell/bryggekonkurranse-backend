package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.AdminUser
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.AdminUserQueryService
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping(ADMIN_USERS_API_PATH, version = AUTH_VERSION)
class AdminUserQueryResource(
    private val userQueries: AdminUserQueryService,
) {
    @GetMapping
    @Operation(summary = "List users for administration")
    fun listUsers(authentication: Authentication): ResponseEntity<List<AdminUser>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(userQueries.listUsers(authentication.actorId()))

    @GetMapping("/page")
    fun listUsersPage(
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "") search: String,
        @RequestParam(defaultValue = "") roles: String,
        @RequestParam(defaultValue = "displayName") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
    ): ResponseEntity<PagedList<AdminUser>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(userQueries.listUsersPage(page, size, search, roles, sort, direction, authentication.actorId()))

    private fun Authentication.actorId() = (principal as SessionUser).userId
}
