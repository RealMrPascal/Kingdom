class TargetedPermission(val self: Permission, val other: Permission) {

    fun hasAny(source: CommandSourceStack): Boolean = source.has(self) || source.has(other)

    fun requiredFor(source: CommandSourceStack, targets: Collection<Entity>): Permission =
        if (targets.all { it == source.entity }) self else other
