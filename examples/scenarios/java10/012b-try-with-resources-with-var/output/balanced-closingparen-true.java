package com.example.showcase;

class Scenario {
    // Scenario 12b: Try-with-resources with var
    public void copyFile(Path source, Path destination) throws IOException {
        try (var input = new FileInputStream(source.toFile());
                var output = new FileOutputStream(destination.toFile());
                var buffered = new BufferedInputStream(input)
        ) {
            buffered.transferTo(output);
        }
    }
}
