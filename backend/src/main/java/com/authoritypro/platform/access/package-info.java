/** Access ownership; the only allowed edge is the narrow audit attempt-admission contract. */
@org.springframework.modulith.ApplicationModule(
        type = org.springframework.modulith.ApplicationModule.Type.CLOSED,
        allowedDependencies = {"audit::attempt-admission"})
package com.authoritypro.platform.access;
