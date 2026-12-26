package me.better.darkcore.rtp.service;

import java.util.random.RandomGenerator;

/** Sample block centres in the intersection of the spawn annulus and the border. */
record SearchBounds(int x, int z, int min, int max, double borderX, double borderZ, double half) {
   record Column(int x, int z) {}

   boolean contains(int bx, int bz) {
      double distance = Math.hypot((double)bx - x, (double)bz - z);
      return distance >= min && distance <= max &&
         Math.abs(bx + .5 - borderX) + .3 < half && Math.abs(bz + .5 - borderZ) + .3 < half;
   }

   Column sample(RandomGenerator rng, java.util.Set<Long> visited) {
      Column point = null;
      // Prefer fresh chunks, but allow another column in a tiny search area.
      for (int i = 0; i < 8; i++) {
         point = sample(rng);
         if (point == null || visited.add(((long)(point.x >> 4) << 32) | ((point.z >> 4) & 0xffffffffL))) break;
      }
      return point;
   }

   Column sample(RandomGenerator rng) {
      if (min < 0 || min > max || half <= .3) return null;
      double dx = Math.abs(borderX - x - .5), dz = Math.abs(borderZ - z - .5);
      double outer = Math.min(max, Math.hypot(dx + half, dz + half));
      double inner = Math.max(min, Math.hypot(Math.max(0, dx - half), Math.max(0, dz - half)));
      if (outer < inner) return null;
      for (int i = 0; i < 256; i++) {
         double angle = rng.nextDouble() * 2 * Math.PI;
         // Equal area per draw. Uniform distance overweights the inner ring.
         double distance = Math.sqrt(inner * inner + rng.nextDouble() * (outer * outer - inner * inner));
         int bx = x + (int)Math.round(distance * Math.cos(angle));
         int bz = z + (int)Math.round(distance * Math.sin(angle));
         if (i % 2 == 1) {
            bx = (int)Math.floor(borderX + (rng.nextDouble()*2 - 1)*half);
            bz = (int)Math.floor(borderZ + (rng.nextDouble()*2 - 1)*half);
         }
         if (contains(bx, bz)) return new Column(bx, bz);
      }
      for (int sign : new int[]{1,-1}) {
         if (contains(x + sign*min,z)) return new Column(x + sign*min,z);
         if (contains(x,z + sign*min)) return new Column(x,z + sign*min);
      }
      return null;
   }
}
