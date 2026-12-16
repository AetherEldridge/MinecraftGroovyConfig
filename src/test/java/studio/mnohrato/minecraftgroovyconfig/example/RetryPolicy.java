package studio.mnohrato.minecraftgroovyconfig.example;

public record RetryPolicy( int maxAttempts, long backoffMillis )
{
}
