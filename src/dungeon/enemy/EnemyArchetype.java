package dungeon.enemy;

/** Catalog entries own base balance; depth scaling is applied once by the floor factory. */
public record EnemyArchetype(String id, String name, int minimumFloor, int hp, int attack, int exp, EnemyBehavior behavior) {
    public EnemyArchetype {
        if (id == null || id.isBlank() || name == null || minimumFloor < 1 || hp < 1 || attack < 1 || exp < 0 || behavior == null)
            throw new IllegalArgumentException("Invalid enemy definition");
    }
}
