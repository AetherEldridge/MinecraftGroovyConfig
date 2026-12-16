package studio.mnohrato.minecraftgroovyconfig.example

class Endpoint
{
	String url
	int weight = 1
	
	@Override
	String toString()
	{
		"Endpoint(url: ${ url }, weight: ${ weight })"
	}
}
