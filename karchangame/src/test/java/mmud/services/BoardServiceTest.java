package mmud.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.NonUniqueResultException;
import jakarta.persistence.Query;

import mmud.database.entities.game.Board;

import org.testng.annotations.Test;

/**
 * ADR-0004 2c.4 review: the news-board lookup tolerates <b>absence</b> (a world need not declare one) but must
 * stay <b>fail-loud on duplicates</b> — the board name is its identity, so the safe cardinality is 0 or 1, never
 * "one of many".
 */
public class BoardServiceTest
{
  private static BoardService withQueryThat(Object outcome)
  {
    EntityManager em = mock(EntityManager.class);
    Query query = mock(Query.class);
    when(em.createNamedQuery(anyString())).thenReturn(query);
    when(query.setParameter(anyString(), anyString())).thenReturn(query);
    if (outcome instanceof RuntimeException e)
    {
      when(query.getSingleResult()).thenThrow(e);
    }
    else
    {
      when(query.getSingleResult()).thenReturn(outcome);
    }
    return new BoardService()
    {
      @Override
      protected EntityManager getEntityManager()
      {
        return em;
      }
    };
  }

  @Test
  public void noNewsBoardIsANormalEmptyResult()
  {
    assertThat(withQueryThat(new NoResultException()).getNewsBoard()).isEmpty();
  }

  @Test
  public void oneNewsBoardIsReturned()
  {
    Board board = new Board();
    assertThat(withQueryThat(board).getNewsBoard()).containsSame(board);
  }

  @Test
  public void twoBoardsOfTheSameNameStayAnIntegrityDefect()
  {
    assertThatThrownBy(() -> withQueryThat(new NonUniqueResultException("two logonmessage boards")).getNewsBoard())
      .isInstanceOf(NonUniqueResultException.class);
  }
}
