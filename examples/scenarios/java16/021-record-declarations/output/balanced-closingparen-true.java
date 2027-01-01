package com.example.showcase;

class Scenario {
    // Scenario 21: Record declarations
    record UserProfile(String name, String email, int age) {}

    record DetailedProfile(
            String firstName,
            String lastName,
            String email,
            String phone,
            String address,
            String city,
            String country,
            int age
    ) {
        DetailedProfile {
            if (age < 0) {
                throw new IllegalArgumentException("Age must be non-negative: " + age);
            }
        }
    }
}
