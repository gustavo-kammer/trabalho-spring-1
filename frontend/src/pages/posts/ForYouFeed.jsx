import { useMemo } from 'react'
import { Link } from 'react-router-dom'
import { feedApi } from '../../api/feed'
import ErrorMessage from '../../components/ErrorMessage'
import Loading from '../../components/Loading'
import RecipeGrid from '../../components/RecipeGrid'
import { useFetch } from '../../hooks/useFetch'

const LIMIT = 12

export default function ForYouFeed() {
  const { data, loading, error, reload } = useFetch(() => feedApi.recommendations({ limit: LIMIT }), [])

  const posts = useMemo(() => (data ?? []).map((item) => item.recipe), [data])
  const recommendations = useMemo(
    () => Object.fromEntries((data ?? []).map((item) => [item.recipe.id, item])),
    [data],
  )

  if (loading && !data) return <Loading text="Montando suas sugestões..." />
  if (error) return <ErrorMessage error={error} onRetry={reload} />

  return (
    <RecipeGrid
      posts={posts}
      recommendations={recommendations}
      emptyTitle="Ainda não temos sugestões para você"
      emptyDescription="Curta, favorite e publique receitas para personalizarmos este feed."
      emptyAction={<Link to="/" className="btn">Ver todas as receitas</Link>}
    />
  )
}
