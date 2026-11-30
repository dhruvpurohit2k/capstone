@Service
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Customer create(Customer entity) {
        if (entity.getId() != null) {
            throw new IllegalArgumentException("New records must use a generated ID");
        }

        String email = entity.getEmail().toLowerCase(Locale.ROOT);

        if (repository.findByEmail(email).isPresent()) {
            throw duplicateEmail();
        }

        entity.setEmail(email);

        try {
            Customer customer = repository.save(entity);
            repository.flush();
            return customer;
        } catch (DataIntegrityViolationException error) {
            if (error.getMostSpecificCause() instanceof SQLException sql
                    && "23505".equals(sql.getSQLState())) {
                throw duplicateEmail();
            }
            throw error;
        }
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findById(long id) {
        return repository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findByEmail(String email) {
        return repository.findByEmail(email.toLowerCase(Locale.ROOT));
    }

    private DuplicateEntityException duplicateEmail() {
        return new DuplicateEntityException(
                "email",
                "A customer with this email already exists"
        );
    }

    @Transactional
    public void seed() {
        List<Map<String, String>> rows = SeedCsv.read("customer");

        repository.lockForSeeding();

        int inserted = 0;

        for (Map<String, String> row : rows) {
            if (repository.findById(
                    Long.parseLong(row.get("customer_id"))
            ).isPresent()) {
                continue;
            }

            inserted += repository.insertSeed(row);
        }

        if (inserted > 0) {
            repository.advanceIdentity();
        }
    }
}