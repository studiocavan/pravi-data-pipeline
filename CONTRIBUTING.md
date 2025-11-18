# Contributing to Pravi Data Pipeline

First off, thank you for considering contributing to Pravi Data Pipeline! It's people like you that make this project such a great tool.

## Code of Conduct

This project and everyone participating in it is governed by our Code of Conduct. By participating, you are expected to uphold this code. Please report unacceptable behavior to conduct@pravi-pipeline.io.

## How Can I Contribute?

### Reporting Bugs

Before creating bug reports, please check the existing issues to avoid duplicates. When you create a bug report, include as many details as possible:

- **Use a clear and descriptive title**
- **Describe the exact steps to reproduce the problem**
- **Provide specific examples**
- **Describe the behavior you observed**
- **Explain the behavior you expected**
- **Include logs and error messages**
- **Specify your environment** (OS, Docker version, Kubernetes version, etc.)

#### Bug Report Template

```markdown
**Describe the bug**
A clear and concise description of what the bug is.

**To Reproduce**
Steps to reproduce the behavior:
1. Deploy with '...'
2. Run command '...'
3. See error

**Expected behavior**
What you expected to happen.

**Logs**
```
Paste relevant logs here
```

**Environment:**
- OS: [e.g. Ubuntu 22.04]
- Docker version: [e.g. 24.0.6]
- Kubernetes version: [e.g. 1.28]
- Component: [e.g. Flink, Spark, Kafka]

**Additional context**
Any other context about the problem.
```

### Suggesting Enhancements

Enhancement suggestions are tracked as GitHub issues. When creating an enhancement suggestion, include:

- **Use a clear and descriptive title**
- **Provide a detailed description of the suggested enhancement**
- **Provide specific examples or use cases**
- **Explain why this enhancement would be useful**

### Pull Requests

1. **Fork the repository** and create your branch from `main`
2. **Make your changes** with clear, concise commits
3. **Add tests** if applicable
4. **Update documentation** to reflect your changes
5. **Ensure tests pass** locally
6. **Submit a pull request**

#### Pull Request Process

1. Update the README.md with details of changes if applicable
2. Update documentation in the `docs/` directory
3. Add your changes to the CHANGELOG.md (if one exists)
4. The PR will be merged once you have approval from at least one maintainer

#### Pull Request Template

```markdown
## Description
Brief description of what this PR does

## Type of Change
- [ ] Bug fix (non-breaking change that fixes an issue)
- [ ] New feature (non-breaking change that adds functionality)
- [ ] Breaking change (fix or feature that would cause existing functionality to change)
- [ ] Documentation update

## Testing
Describe the tests you ran and how to reproduce them:
- [ ] Unit tests
- [ ] Integration tests
- [ ] Manual testing

## Checklist
- [ ] My code follows the code style of this project
- [ ] I have updated the documentation
- [ ] I have added tests to cover my changes
- [ ] All new and existing tests pass
- [ ] I have updated the CHANGELOG (if applicable)

## Related Issues
Fixes #(issue number)
```

## Development Setup

### Prerequisites

- Docker and Docker Compose
- JDK 11+
- Gradle 8.4+ (or use wrapper)
- SBT 1.9+ (for Spark jobs)
- Make

### Setting Up Your Development Environment

```bash
# Clone your fork
git clone https://github.com/YOUR_USERNAME/pravi-data-pipeline.git
cd pravi-data-pipeline

# Add upstream remote
git remote add upstream https://github.com/yourusername/pravi-data-pipeline.git

# Create a new branch
git checkout -b feature/my-new-feature

# Start the development environment
make docker-up-dev

# Make your changes
# ...

# Run tests
make test

# Build
make build
```

### Coding Standards

#### Kotlin (Flink Jobs)

- Follow [Kotlin Coding Conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Use meaningful variable and function names
- Add KDoc comments for public APIs
- Keep functions small and focused
- Use data classes for DTOs

```kotlin
/**
 * Processes incoming events and enriches them with metadata
 *
 * @param event The raw event to process
 * @return The enriched event
 */
fun processEvent(event: Event): ProcessedEvent {
    // Implementation
}
```

#### Scala (Spark Jobs)

- Follow [Scala Style Guide](https://docs.scala-lang.org/style/)
- Use immutable data structures when possible
- Prefer functional programming patterns
- Add ScalaDoc comments for public APIs

```scala
/**
 * Processes a batch of data from the input path
 *
 * @param df Input DataFrame
 * @return Processed DataFrame
 */
def processData(df: DataFrame): DataFrame = {
  // Implementation
}
```

#### YAML (Kubernetes Manifests)

- Use 2 spaces for indentation
- Include comments explaining complex configurations
- Follow Kubernetes best practices
- Validate with `kubectl apply --dry-run=client`

#### Groovy (Jenkins Pipelines)

- Use declarative pipelines when possible
- Include error handling
- Add comments for complex logic
- Test pipelines in a dev environment first

### Testing

#### Unit Tests

```bash
# Flink
cd flink-jobs
./gradlew test

# Spark
cd spark-jobs
sbt test
```

#### Integration Tests

```bash
# Start services
make docker-up-dev

# Run integration tests
make test-integration
```

#### Manual Testing

1. Start the local environment: `make docker-up`
2. Generate test data: `./scripts/generate-test-data.py --count 1000`
3. Submit your job via the Flink/Spark UI
4. Verify results in Kafka UI or logs

### Commit Messages

Follow the [Conventional Commits](https://www.conventionalcommits.org/) specification:

```
<type>(<scope>): <subject>

<body>

<footer>
```

**Types:**
- `feat`: A new feature
- `fix`: A bug fix
- `docs`: Documentation only changes
- `style`: Changes that don't affect code meaning (formatting, etc.)
- `refactor`: Code change that neither fixes a bug nor adds a feature
- `perf`: Performance improvement
- `test`: Adding missing tests
- `chore`: Changes to build process or auxiliary tools

**Examples:**

```
feat(flink): add windowed aggregation job

Implement a new Flink job that performs time-windowed aggregations
on metric events with configurable window sizes.

Closes #123
```

```
fix(docker): resolve Kafka connection timeout

Increase healthcheck timeout for Kafka service and add retry logic
to prevent connection failures during startup.

Fixes #456
```

### Documentation

- Update README.md for user-facing changes
- Update docs/ for detailed guides
- Add inline comments for complex logic
- Include examples in documentation
- Keep documentation up-to-date with code changes

## Project Structure

```
pravi-data-pipeline/
├── flink-jobs/           # Flink Kotlin applications
├── spark-jobs/           # Spark Scala applications
├── docker/               # Docker Compose files
├── kubernetes/           # K8s manifests
├── jenkins/              # CI/CD pipelines
├── argocd/               # GitOps configs
├── scripts/              # Utility scripts
├── docs/                 # Documentation
└── .github/              # GitHub workflows
```

## Community

### Getting Help

- **GitHub Discussions**: For questions and discussions
- **GitHub Issues**: For bug reports and feature requests
- **Email**: community@pravi-pipeline.io

### Communication Channels

- **Slack**: [Join our Slack](https://pravi-pipeline.slack.com)
- **Twitter**: [@PraviPipeline](https://twitter.com/PraviPipeline)
- **Blog**: [blog.pravi-pipeline.io](https://blog.pravi-pipeline.io)

## Recognition

Contributors will be recognized in:
- README.md contributors section
- Release notes
- Project website (coming soon)

## License

By contributing, you agree that your contributions will be licensed under the MIT License.

## Questions?

Feel free to reach out:
- Open a [GitHub Discussion](https://github.com/yourusername/pravi-data-pipeline/discussions)
- Email: contribute@pravi-pipeline.io

Thank you for contributing to Pravi Data Pipeline! 🚀
