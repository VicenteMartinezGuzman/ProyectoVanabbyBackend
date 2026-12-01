-- Permite guardar hashes PBKDF2 cifrados con AES sin truncarlos.
ALTER TABLE empleado
    ALTER COLUMN clave_hash TYPE TEXT;
